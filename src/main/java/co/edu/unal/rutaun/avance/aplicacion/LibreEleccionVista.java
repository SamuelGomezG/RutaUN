package co.edu.unal.rutaun.avance.aplicacion;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.Optional;

/**
 * Vista del avance de libre elección que se muestra en el formulario (UC03-HU03, Requisito 1.4, 3):
 * los créditos aprobados y en curso guardados, cuántos faltan para la exigencia del consolidado (si
 * se conoce) y la evaluación del excedente. El controlador la usa para precargar el formulario y
 * mostrar el estado derivado del avance guardado en cada {@code GET}.
 *
 * <p>No expone datos personales en {@link #toString()} (Requisito 7.2 / I5, Ley 1581 de 2012).
 *
 * @param aprobados créditos aprobados guardados; no null
 * @param enCurso créditos en curso guardados, si los hay; no null
 * @param periodoEnCurso periodo del registro en curso, si lo hay; no null
 * @param faltan créditos que faltan para la exigencia, si se conoce; no null
 * @param evaluacion evaluación del excedente; no null
 */
public record LibreEleccionVista(
    Creditos aprobados,
    Optional<Creditos> enCurso,
    Optional<PeriodoAcademico> periodoEnCurso,
    Optional<Creditos> faltan,
    EvaluacionDeExigenciaVista evaluacion) {

  /** Exige todos los datos y que el en curso y su periodo vayan juntos. */
  public LibreEleccionVista {
    ArgumentChecks.obligatorio(aprobados, "aprobados");
    ArgumentChecks.obligatorio(enCurso, "enCurso");
    ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    ArgumentChecks.obligatorio(faltan, "faltan");
    ArgumentChecks.obligatorio(evaluacion, "evaluacion");
    if (enCurso.isPresent() != periodoEnCurso.isPresent()) {
      throw new IllegalArgumentException("enCurso y periodoEnCurso deben ir juntos");
    }
  }

  /**
   * No expone el conteo de créditos, que es un dato personal (Requisito 7.2 / I5, Ley 1581 de
   * 2012): no puede filtrarse a logs ni a mensajes de diagnóstico.
   */
  @Override
  public String toString() {
    return "LibreEleccionVista";
  }
}
