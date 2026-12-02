package co.edu.unal.rutaun.avance.dominio;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;

/**
 * Créditos de libre elección que el estudiante declara aprobados (Requisito 1.1). Envuelve {@link
 * Creditos}, que ya garantiza un entero mayor o igual a 0 (Requisito 2.3).
 *
 * @param creditos los créditos aprobados declarados; no null
 */
public record LibreEleccionAprobada(Creditos creditos) {

  /** Rechaza un valor nulo. */
  public LibreEleccionAprobada {
    ArgumentChecks.obligatorio(creditos, "creditos");
  }

  /**
   * Devuelve una libre elección aprobada con los créditos sumados a los de {@code otros} (Requisito
   * 6.1). Delega en {@link Creditos#suma(Creditos)}.
   *
   * @param otros créditos que se suman a los aprobados; no null
   * @return una nueva {@link LibreEleccionAprobada} con la suma
   */
  public LibreEleccionAprobada suma(Creditos otros) {
    return new LibreEleccionAprobada(creditos.suma(otros));
  }

  /**
   * No expone el conteo de créditos, que es un dato personal (Requisito 7.2 / I5, Ley 1581 de
   * 2012): no puede filtrarse a logs ni a mensajes de diagnóstico.
   */
  @Override
  public String toString() {
    return "LibreEleccionAprobada";
  }
}
