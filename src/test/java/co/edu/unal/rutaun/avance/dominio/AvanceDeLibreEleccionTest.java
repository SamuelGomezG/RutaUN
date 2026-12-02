package co.edu.unal.rutaun.avance.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unal.rutaun.avance.dominio.EvaluacionDeExigencia.DentroDeLaExigencia;
import co.edu.unal.rutaun.avance.dominio.EvaluacionDeExigencia.Excedente;
import co.edu.unal.rutaun.avance.dominio.EvaluacionDeExigencia.ExigenciaNoDisponible;
import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.compartido.ProgramaId;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias del dominio de {@code avance} (Requisito 8.2, 8.4, 8.6). Dominio puro: sin
 * Spring. Datos sintéticos; nunca datos personales reales (Requisito 7.3 / I5).
 */
class AvanceDeLibreEleccionTest {

  /** Estudiante sintético de prueba (no es un dato personal real, Requisito 7.3 / I5). */
  private static final EstudianteId ESTUDIANTE = EstudianteId.nuevo();

  /** Programa sintético de prueba. */
  private static final ProgramaId PROGRAMA = ProgramaId.nuevo();

  /** Periodo en curso sintético y fijo para que las pruebas sean deterministas. */
  private static final PeriodoAcademico PERIODO_EN_CURSO = PeriodoAcademico.desdeTexto("2026-2");

  @Test
  void uc03_ext4b_excedenteSobreLaExigenciaSeCalcula() {
    // Aprobados (20) por encima de una exigencia de 15 ⇒ excedente de 5 (Requisito 3.1, ext. 4b).
    AvanceDeLibreEleccion avance =
        AvanceDeLibreEleccion.registrarVacio(ESTUDIANTE, PROGRAMA)
            .reemplazarAprobados(new Creditos(20));

    EvaluacionDeExigencia evaluacion =
        avance.evaluar(Optional.of(new Creditos(15)), PERIODO_EN_CURSO);

    assertThat(evaluacion).isInstanceOf(Excedente.class);
    assertThat(((Excedente) evaluacion).excedente()).isEqualTo(new Creditos(5));
  }

  @Test
  void uc03_ext3e_materiaFueraDeLaMallaSumaAAprobados() {
    // Una materia fuera de la malla contada como libre elección SUMA a los aprobados (Requisito 6).
    AvanceDeLibreEleccion avance =
        AvanceDeLibreEleccion.registrarVacio(ESTUDIANTE, PROGRAMA)
            .reemplazarAprobados(new Creditos(8))
            .sumarMateriaFueraDeLaMalla(new Creditos(3));

    assertThat(avance.aprobados().creditos()).isEqualTo(new Creditos(11));
  }

  @Test
  void uc03_paso3_aprobadosReemplazaYMateriaFueraSuma() {
    // registrarAprobados REEMPLAZA el valor anterior; la materia fuera de la malla SUMA
    // (Requisito 1 vs Requisito 6).
    AvanceDeLibreEleccion avance =
        AvanceDeLibreEleccion.registrarVacio(ESTUDIANTE, PROGRAMA)
            .reemplazarAprobados(new Creditos(10))
            .reemplazarAprobados(new Creditos(6));

    // El segundo registro reemplaza al primero: queda 6, no 16.
    assertThat(avance.aprobados().creditos()).isEqualTo(new Creditos(6));

    // En cambio, la materia fuera de la malla se suma a lo que ya hay: 6 + 4 = 10.
    AvanceDeLibreEleccion conMateriaFuera = avance.sumarMateriaFueraDeLaMalla(new Creditos(4));
    assertThat(conMateriaFuera.aprobados().creditos()).isEqualTo(new Creditos(10));
  }

  @Test
  void uc03_req53_porActualizarCuentaComoAprobadoYDentroDeLaExigencia() {
    // Créditos en curso registrados en un periodo ANTERIOR al periodo en curso están por actualizar
    // (Requisito 5.1) y S10 los cuenta como aprobados al medir cuánto falta (Requisito 5.3).
    PeriodoAcademico periodoAnterior = PeriodoAcademico.desdeTexto("2026-1");
    AvanceDeLibreEleccion avance =
        AvanceDeLibreEleccion.registrarVacio(ESTUDIANTE, PROGRAMA)
            .reemplazarAprobados(new Creditos(9))
            .registrarEnCurso(new Creditos(3), periodoAnterior);

    // Hay por actualizar (el registro es de un periodo anterior al periodo en curso, Requisito
    // 5.1).
    assertThat(avance.tienePorActualizar(PERIODO_EN_CURSO)).isTrue();

    // Los créditos que cuentan son los aprobados (9) más los en curso por actualizar (3) = 12
    // (Requisito 5.3, S10).
    assertThat(avance.creditosQueCuentan(PERIODO_EN_CURSO)).isEqualTo(new Creditos(12));

    // 12 contra una exigencia de 12 ⇒ dentro de la exigencia, sin excedente (Requisito 3.4).
    EvaluacionDeExigencia evaluacion =
        avance.evaluar(Optional.of(new Creditos(12)), PERIODO_EN_CURSO);
    assertThat(evaluacion).isInstanceOf(DentroDeLaExigencia.class);
  }

  @Test
  void uc03_req51_enCursoDelPeriodoActualNoEstaPorActualizar() {
    // Los créditos en curso registrados en el MISMO periodo en curso no están por actualizar
    // (Requisito 5.1): no cuentan como aprobados (Requisito 5.3) ni bloquean.
    AvanceDeLibreEleccion avance =
        AvanceDeLibreEleccion.registrarVacio(ESTUDIANTE, PROGRAMA)
            .reemplazarAprobados(new Creditos(9))
            .registrarEnCurso(new Creditos(3), PERIODO_EN_CURSO);

    assertThat(avance.tienePorActualizar(PERIODO_EN_CURSO)).isFalse();
    // Solo cuentan los aprobados (9); el en curso del periodo actual no se suma (Requisito 5.3).
    assertThat(avance.creditosQueCuentan(PERIODO_EN_CURSO)).isEqualTo(new Creditos(9));
  }

  @Test
  void uc03_req4_sinExigenciaDisponibleNoCalculaExcedente() {
    // Sin exigencia disponible (sin consolidado o sin componente de libre elección) ⇒
    // ExigenciaNoDisponible, sin inventar un valor por defecto (Requisito 4).
    AvanceDeLibreEleccion avance =
        AvanceDeLibreEleccion.registrarVacio(ESTUDIANTE, PROGRAMA)
            .reemplazarAprobados(new Creditos(99));

    EvaluacionDeExigencia evaluacion = avance.evaluar(Optional.empty(), PERIODO_EN_CURSO);

    assertThat(evaluacion).isInstanceOf(ExigenciaNoDisponible.class);
  }
}
