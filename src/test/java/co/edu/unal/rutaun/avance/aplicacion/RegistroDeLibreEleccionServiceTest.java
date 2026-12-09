package co.edu.unal.rutaun.avance.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unal.rutaun.avance.persistencia.AvanceDeLibreEleccionEntity;
import co.edu.unal.rutaun.avance.persistencia.AvanceDeLibreEleccionRepository;
import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ParteDelAnio;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.periodoencurso.PeriodoEnCursoFacade;
import co.edu.unal.rutaun.puertos.IdentidadDelEstudiante;
import co.edu.unal.rutaun.soporte.ConsultaNormativaFalsa;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Orquestador de UC03-HU03 (#15): pruebas unitarias del {@link RegistroDeLibreEleccionService} con
 * dobles (Mockito y falsos de {@code docs/proceso/pruebas.md}). Todos los datos son sintéticos
 * (Requisito 7.3 / I5): nunca datos personales reales.
 */
class RegistroDeLibreEleccionServiceTest {

  private static final EstudianteId ESTUDIANTE =
      new EstudianteId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));
  private static final ProgramaId PROGRAMA = ConsultaNormativaFalsa.SISTEMAS;
  private static final PeriodoAcademico PERIODO_EN_CURSO =
      new PeriodoAcademico(2026, ParteDelAnio.SEGUNDO);
  private static final PeriodoAcademico PERIODO_ANTERIOR =
      new PeriodoAcademico(2026, ParteDelAnio.PRIMERO);

  /**
   * Identidad falsa: entrega un estudiante y un programa sintéticos fijos (SUP-2, Requisito 7.1).
   */
  private static final class IdentidadFalsa implements IdentidadDelEstudiante {

    @Override
    public EstudianteId estudiante() {
      return ESTUDIANTE;
    }

    @Override
    public ProgramaId programa() {
      return PROGRAMA;
    }
  }

  private final IdentidadDelEstudiante identidad = new IdentidadFalsa();
  private final PeriodoEnCursoFacade periodoEnCurso = () -> PERIODO_EN_CURSO;
  private final AvanceDeLibreEleccionRepository avances =
      mock(AvanceDeLibreEleccionRepository.class);

  @Test
  void uc03_ext2c_bloqueaEnCursoConPorActualizar() {
    // Avance guardado con créditos en curso de un periodo ANTERIOR al periodo en curso: hay por
    // actualizar (ext. 2c, Requisito 5.1). La fachada de normativa tiene exigencia, pero el bloqueo
    // ocurre antes de evaluarla.
    ConsultaNormativaFacade normativa =
        ConsultaNormativaFalsa.conReglas().conExigenciaDeLibreEleccion(new Creditos(10));
    AvanceDeLibreEleccionEntity existente =
        new AvanceDeLibreEleccionEntity(
            UUID.randomUUID(),
            ESTUDIANTE.valor(),
            PROGRAMA.valor(),
            6,
            4,
            PERIODO_ANTERIOR.toString(),
            1);
    when(avances.findByEstudianteIdAndProgramaId(ESTUDIANTE.valor(), PROGRAMA.valor()))
        .thenReturn(Optional.of(existente));
    RegistroDeLibreEleccionService servicio =
        new RegistroDeLibreEleccionService(identidad, normativa, periodoEnCurso, avances);

    RegistroDeLibreEleccion resultado = servicio.registrarEnCurso(new Creditos(3));

    assertThat(resultado).isEqualTo(new RegistroDeLibreEleccion.Bloqueado(PERIODO_EN_CURSO));
    verify(avances, never()).save(any());
  }

  @Test
  void uc03_ext4b_sinConsolidadoGuardaYNoCalculaExcedente() {
    // Sin consolidado vigente: ni versión ni exigencia. ConsultaNormativaFalsa siempre devuelve un
    // consolidado para SISTEMAS, así que para expresar "sin consolidado" se usa un mock de la
    // fachada que devuelve vacío en ambas consultas (Requisito 4, ext. 4b).
    ConsultaNormativaFacade normativa = mock(ConsultaNormativaFacade.class);
    when(normativa.consolidadoVigente(PROGRAMA)).thenReturn(Optional.empty());
    when(normativa.exigenciaDeLibreEleccion(PROGRAMA)).thenReturn(Optional.empty());
    when(avances.findByEstudianteIdAndProgramaId(ESTUDIANTE.valor(), PROGRAMA.valor()))
        .thenReturn(Optional.empty());
    RegistroDeLibreEleccionService servicio =
        new RegistroDeLibreEleccionService(identidad, normativa, periodoEnCurso, avances);

    RegistroDeLibreEleccion resultado = servicio.registrarAprobados(new Creditos(15));

    // Guardó, no calcula excedente ni asume exigencia por defecto: ExigenciaNoDisponible
    // (Requisito 4). No "DentroDeLaExigencia", que inventaría un valor de referencia.
    assertThat(resultado)
        .isEqualTo(
            new RegistroDeLibreEleccion.Registrado(
                new EvaluacionDeExigenciaVista.ExigenciaNoDisponible()));
    // Guardó la fila (ext. 4b, Requisito 4.1) sin versión del consolidado (Requisito 1.3).
    ArgumentCaptor<AvanceDeLibreEleccionEntity> guardada =
        ArgumentCaptor.forClass(AvanceDeLibreEleccionEntity.class);
    verify(avances).save(guardada.capture());
    assertThat(guardada.getValue().getVersionConsolidado()).isNull();
    assertThat(guardada.getValue().getCreditosAprobados()).isEqualTo(15);
  }

  @Test
  void uc03_ext4b_consultaPrecargaCreditosYCuantoFalta() {
    // GET de solo lectura: precarga los créditos guardados y calcula cuánto falta (Requisito 1.4,
    // 3.1). Aprobados 6 + en curso 2 = 8 contra una exigencia de 10 ⇒ faltan 2 (UC03 ext. 4b).
    ConsultaNormativaFacade normativa =
        ConsultaNormativaFalsa.conReglas().conExigenciaDeLibreEleccion(new Creditos(10));
    AvanceDeLibreEleccionEntity guardado =
        new AvanceDeLibreEleccionEntity(
            UUID.randomUUID(),
            ESTUDIANTE.valor(),
            PROGRAMA.valor(),
            6,
            2,
            PERIODO_EN_CURSO.toString(),
            1);
    when(avances.findByEstudianteIdAndProgramaId(ESTUDIANTE.valor(), PROGRAMA.valor()))
        .thenReturn(Optional.of(guardado));
    RegistroDeLibreEleccionService servicio =
        new RegistroDeLibreEleccionService(identidad, normativa, periodoEnCurso, avances);

    LibreEleccionVista vista = servicio.consultar();

    assertThat(vista.aprobados()).isEqualTo(new Creditos(6));
    assertThat(vista.enCurso()).contains(new Creditos(2));
    assertThat(vista.periodoEnCurso()).contains(PERIODO_EN_CURSO);
    assertThat(vista.faltan()).contains(new Creditos(2));
    assertThat(vista.evaluacion())
        .isInstanceOf(EvaluacionDeExigenciaVista.DentroDeLaExigencia.class);
    verify(avances, never()).save(any());
  }
}
