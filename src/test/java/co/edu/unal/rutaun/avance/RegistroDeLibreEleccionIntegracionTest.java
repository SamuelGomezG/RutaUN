package co.edu.unal.rutaun.avance;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unal.rutaun.avance.aplicacion.EvaluacionDeExigenciaVista;
import co.edu.unal.rutaun.avance.aplicacion.LibreEleccionVista;
import co.edu.unal.rutaun.avance.aplicacion.RegistroDeLibreEleccion;
import co.edu.unal.rutaun.avance.aplicacion.RegistroDeLibreEleccionService;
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
import co.edu.unal.rutaun.soporte.PruebaDeIntegracion;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * Prueba de integración de extremo a extremo de UC03-HU03 (#15) con persistencia real en H2 en
 * memoria bajo el perfil {@code test} (Requisito 8.8; GE 1, GE 4). Ejercita el flujo completo de
 * registro contra el servicio y el repositorio reales y las migraciones de producción y de humo:
 * registra aprobados (reemplaza), suma una materia fuera de la malla, registra en curso, y luego
 * lee de vuelta tanto por la consulta del servicio como por la fila persistida en H2, verificando
 * que la evaluación de la exigencia (excedente / dentro de la exigencia) coincide con la exigencia
 * configurada. Todos los datos son sintéticos (Requisito 7.3 / I5).
 *
 * <p>Determinismo (ver tarea 8): bajo el perfil {@code test} las migraciones crean tablas vacías y
 * nada siembra los programas (la semilla de desarrollo es {@code @Profile("dev")}), de modo que el
 * adaptador provisional {@code IdentidadFijaDeDesarrollo} no encontraría el programa de Ingeniería
 * de Sistemas y lanzaría {@code IllegalStateException}. Por eso se usa el fallback determinista: un
 * {@code @Bean @Primary IdentidadDelEstudiante} fijo (patrón de las pruebas web de {@code
 * normativa}) y un {@code @Bean @Primary ConsultaNormativaFacade} falso con una exigencia
 * configurada, para que el flujo de extremo a extremo sea independiente del estado de la base
 * mientras sigue ejercitando el servicio, el repositorio y la persistencia reales del módulo {@code
 * avance}.
 */
@PruebaDeIntegracion
@Import(RegistroDeLibreEleccionIntegracionTest.Dobles.class)
class RegistroDeLibreEleccionIntegracionTest {

  /** Estudiante sintético fijo que entrega la identidad de prueba (Requisito 7.1). */
  private static final EstudianteId ESTUDIANTE =
      new EstudianteId(UUID.fromString("00000000-0000-0000-0000-0000000000e2"));

  /** Programa del estudiante de prueba: el de la fachada falsa (Requisito 7.1). */
  private static final ProgramaId PROGRAMA = ConsultaNormativaFalsa.SISTEMAS;

  /** Exigencia de libre elección del consolidado de prueba: 10 créditos (Requisito 3.3). */
  private static final Creditos EXIGENCIA = new Creditos(10);

  /** Periodo en curso fijo del doble de la fachada de periodo. */
  private static final PeriodoAcademico PERIODO = new PeriodoAcademico(2026, ParteDelAnio.PRIMERO);

  /**
   * Dobles {@code @Primary} de identidad y fachadas: ganan sobre el adaptador provisional y los
   * servicios reales, de modo que la prueba no depende de que H2 tenga sembrados los programas.
   */
  @TestConfiguration
  static class Dobles {

    /** Identidad fija de prueba: entrega el estudiante y el programa sintéticos (Requisito 7.1). */
    @Bean
    @Primary
    IdentidadDelEstudiante identidad() {
      return new IdentidadDelEstudiante() {
        @Override
        public EstudianteId estudiante() {
          return ESTUDIANTE;
        }

        @Override
        public ProgramaId programa() {
          return PROGRAMA;
        }
      };
    }

    /**
     * Normativa falsa con un consolidado vigente y una exigencia de libre elección (Requisito 3.3).
     */
    @Bean
    @Primary
    ConsultaNormativaFacade consultaNormativa() {
      return ConsultaNormativaFalsa.conReglas().conExigenciaDeLibreEleccion(EXIGENCIA);
    }

    /** Periodo en curso fijo. */
    @Bean
    @Primary
    PeriodoEnCursoFacade periodoEnCurso() {
      return () -> PERIODO;
    }
  }

  @Autowired private RegistroDeLibreEleccionService servicio;
  @Autowired private AvanceDeLibreEleccionRepository avances;

  @Test
  void uc03_hu03_registroDeExtremoAExtremoEnH2() {
    // Punto de partida: el estudiante aún no registró nada (Requisito 1.4); no hay fila en H2.
    assertThat(avances.findByEstudianteIdAndProgramaId(ESTUDIANTE.valor(), PROGRAMA.valor()))
        .isEmpty();

    // (1) Registrar (reemplaza) 6 créditos aprobados: 6 <= 10 ⇒ dentro de la exigencia
    // (Requisito 1.1, 3.4). Se persiste una fila nueva en H2.
    RegistroDeLibreEleccion tras6 = servicio.registrarAprobados(new Creditos(6));
    assertThat(evaluacionDe(tras6))
        .isInstanceOf(EvaluacionDeExigenciaVista.DentroDeLaExigencia.class);

    AvanceDeLibreEleccionEntity fila = filaPersistida();
    assertThat(fila.getCreditosAprobados()).isEqualTo(6);
    assertThat(fila.getVersionConsolidado()).isEqualTo(1);
    UUID idTrasInsertar = fila.getId();

    // (2) Sumar una materia fuera de la malla de 3 créditos: suma (no reemplaza) ⇒ 6 + 3 = 9,
    // todavía dentro de la exigencia (Requisito 6.1, 6.3). Actualiza la misma fila (mismo id).
    RegistroDeLibreEleccion tras9 = servicio.sumarMateriaFueraDeLaMalla(new Creditos(3));
    assertThat(evaluacionDe(tras9))
        .isInstanceOf(EvaluacionDeExigenciaVista.DentroDeLaExigencia.class);
    assertThat(filaPersistida().getCreditosAprobados()).isEqualTo(9);

    // (3) Registrar (reemplaza) aprobados con 12: 12 > 10 ⇒ excedente de 2 (Requisito 1.1, 3.1).
    RegistroDeLibreEleccion tras12 = servicio.registrarAprobados(new Creditos(12));
    EvaluacionDeExigenciaVista excedente = evaluacionDe(tras12);
    assertThat(excedente).isInstanceOf(EvaluacionDeExigenciaVista.Excedente.class);
    assertThat(((EvaluacionDeExigenciaVista.Excedente) excedente).excedente())
        .isEqualTo(new Creditos(2));
    assertThat(filaPersistida().getCreditosAprobados()).isEqualTo(12);

    // (4) Registrar 4 créditos en curso del periodo en curso: no hay por actualizar, se registra
    // (Requisito 1.2, 5.2). La fila guarda los créditos en curso y su periodo.
    RegistroDeLibreEleccion enCurso = servicio.registrarEnCurso(new Creditos(4));
    assertThat(enCurso).isInstanceOf(RegistroDeLibreEleccion.Registrado.class);
    AvanceDeLibreEleccionEntity conEnCurso = filaPersistida();
    assertThat(conEnCurso.getCreditosEnCurso()).isEqualTo(4);
    assertThat(conEnCurso.getPeriodoEnCurso()).isEqualTo(PERIODO.toString());

    // Nunca se creó una segunda fila para el mismo par (estudiante, programa): se reutilizó el id
    // (respeta UNIQUE (estudiante_id, programa_id); Requisito 7.1 / I5). Se filtra por el par para
    // no depender de otras pruebas que compartan la base en memoria.
    assertThat(conEnCurso.getId()).isEqualTo(idTrasInsertar);
    assertThat(
            avances.findAll().stream()
                .filter(
                    guardada ->
                        guardada.getEstudianteId().equals(ESTUDIANTE.valor())
                            && guardada.getProgramaId().equals(PROGRAMA.valor()))
                .count())
        .isEqualTo(1);

    // (5) Leer de vuelta por la consulta de solo lectura del servicio: precarga los créditos
    // guardados y refleja el excedente actual derivado del avance persistido. Cuentan los aprobados
    // (12) y los en curso (4): 16 contra una exigencia de 10 deja un excedente de 6 (UC03 ext. 4b,
    // Requisito 3.1); no faltan créditos.
    LibreEleccionVista consultada = servicio.consultar();
    assertThat(consultada.aprobados()).isEqualTo(new Creditos(12));
    assertThat(consultada.enCurso()).contains(new Creditos(4));
    assertThat(consultada.periodoEnCurso()).contains(PERIODO);
    assertThat(consultada.faltan()).contains(new Creditos(0));
    assertThat(consultada.evaluacion()).isInstanceOf(EvaluacionDeExigenciaVista.Excedente.class);
    assertThat(((EvaluacionDeExigenciaVista.Excedente) consultada.evaluacion()).excedente())
        .isEqualTo(new Creditos(6));
  }

  /** La fila persistida del estudiante de prueba; falla si no existe. */
  private AvanceDeLibreEleccionEntity filaPersistida() {
    Optional<AvanceDeLibreEleccionEntity> fila =
        avances.findByEstudianteIdAndProgramaId(ESTUDIANTE.valor(), PROGRAMA.valor());
    assertThat(fila).isPresent();
    return fila.orElseThrow();
  }

  /**
   * La evaluación de la exigencia de un resultado {@code Registrado}; falla si fue {@code
   * Bloqueado}.
   */
  private static EvaluacionDeExigenciaVista evaluacionDe(RegistroDeLibreEleccion resultado) {
    assertThat(resultado).isInstanceOf(RegistroDeLibreEleccion.Registrado.class);
    return ((RegistroDeLibreEleccion.Registrado) resultado).evaluacion();
  }
}
