package co.edu.unal.rutaun.avance.aplicacion;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;

/**
 * Vista de presentación del resultado de evaluar los créditos de libre elección contra la exigencia
 * del consolidado vigente (Requisito 3, 4). Es la traducción de {@link
 * co.edu.unal.rutaun.avance.dominio.EvaluacionDeExigencia} a la capa de aplicación: un resultado
 * sellado sobre el que el controlador hace un {@code switch} exhaustivo, no una excepción.
 */
public sealed interface EvaluacionDeExigenciaVista {

  /**
   * La suma de créditos que cuentan supera la exigencia: para el plan solo cuentan los exigidos
   * (Requisito 3.1).
   *
   * @param excedente los créditos que superan la exigencia; no null
   */
  record Excedente(Creditos excedente) implements EvaluacionDeExigenciaVista {

    /** Rechaza un valor nulo. */
    public Excedente {
      ArgumentChecks.obligatorio(excedente, "excedente");
    }

    /**
     * No expone el conteo de créditos, que es un dato personal (Requisito 7.2 / I5, Ley 1581 de
     * 2012): no puede filtrarse a logs ni a mensajes de diagnóstico.
     */
    @Override
    public String toString() {
      return "Excedente";
    }
  }

  /** La suma de créditos que cuentan es menor o igual que la exigencia (Requisito 3.4). */
  record DentroDeLaExigencia() implements EvaluacionDeExigenciaVista {}

  /**
   * No hay exigencia de libre elección disponible: no existe consolidado vigente o no tiene
   * componente de libre elección, y no se inventa un valor por defecto (Requisito 4).
   */
  record ExigenciaNoDisponible() implements EvaluacionDeExigenciaVista {}
}
