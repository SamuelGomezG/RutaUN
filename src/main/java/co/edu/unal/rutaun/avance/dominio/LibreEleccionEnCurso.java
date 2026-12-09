package co.edu.unal.rutaun.avance.dominio;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;

/**
 * Créditos de libre elección que el estudiante declara en curso en un solo periodo, junto con el
 * periodo en que se registraron (Requisito 1.2, GE 4, GE/I6).
 *
 * @param creditos los créditos en curso declarados; no null
 * @param periodo el periodo académico en que se registraron; no null
 */
public record LibreEleccionEnCurso(Creditos creditos, PeriodoAcademico periodo) {

  /** Rechaza valores nulos. */
  public LibreEleccionEnCurso {
    ArgumentChecks.obligatorio(creditos, "creditos");
    ArgumentChecks.obligatorio(periodo, "periodo");
  }

  /**
   * Indica si estos créditos en curso están por actualizar: se registraron en un periodo anterior
   * al periodo en curso (Requisito 5.1, S10).
   *
   * @param periodoEnCurso el periodo en curso contra el que se compara; no null
   * @return {@code true} si el periodo del registro es anterior al periodo en curso
   */
  public boolean esPorActualizar(PeriodoAcademico periodoEnCurso) {
    return periodo.compareTo(ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso")) < 0;
  }

  /**
   * No expone el conteo de créditos, que es un dato personal (Requisito 7.2 / I5, Ley 1581 de
   * 2012): no puede filtrarse a logs ni a mensajes de diagnóstico.
   */
  @Override
  public String toString() {
    return "LibreEleccionEnCurso";
  }
}
