package co.edu.unal.rutaun.avance.dominio;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;

/**
 * Resultado de evaluar los créditos de libre elección contra la exigencia del consolidado vigente.
 * Es un resultado sellado sobre el que el servicio y la vista hacen un {@code switch} exhaustivo,
 * no una excepción.
 */
public sealed interface EvaluacionDeExigencia {

  /**
   * La suma de créditos que cuentan supera la exigencia: para el plan solo cuentan los exigidos
   * (Requisito 3.1).
   *
   * @param excedente los créditos que superan la exigencia; no null
   */
  record Excedente(Creditos excedente) implements EvaluacionDeExigencia {

    /** Rechaza un valor nulo. */
    public Excedente {
      ArgumentChecks.obligatorio(excedente, "excedente");
    }
  }

  /** La suma de créditos que cuentan es menor o igual que la exigencia (Requisito 3.4). */
  record DentroDeLaExigencia() implements EvaluacionDeExigencia {}

  /**
   * No hay exigencia de libre elección disponible: no existe consolidado vigente o no tiene
   * componente de libre elección, y no se inventa un valor por defecto (Requisito 4).
   */
  record ExigenciaNoDisponible() implements EvaluacionDeExigencia {}
}
