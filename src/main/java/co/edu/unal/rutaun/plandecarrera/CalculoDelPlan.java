package co.edu.unal.rutaun.plandecarrera;

/**
 * Estrategia de cálculo del plan de carrera (decisión 0001, «CalculoDelPlan»).
 *
 * <p>Devuelve siempre uno de los cuatro resultados de {@link ResultadoCalculo}: un plan calculado,
 * la constancia de que no existe plan, el plazo agotado o un fallo del motor que no permite
 * concluir nada sobre la normativa.
 */
public interface CalculoDelPlan {

  /**
   * Calcula el plan con el modelo, el avance y el tope con que se construyó la implementación.
   *
   * @return el resultado del cálculo
   */
  ResultadoCalculo calcular();
}
