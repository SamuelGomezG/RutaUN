package co.edu.unal.rutaun.compartido;

import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.UUID;

/** Identificador tipado de un estudiante: un UUID generado en el dominio. */
public record EstudianteId(UUID valor) {

  /** Rechaza un valor nulo. */
  public EstudianteId {
    ArgumentChecks.obligatorio(valor, "valor");
  }

  /** Genera el identificador de un estudiante nuevo. */
  public static EstudianteId nuevo() {
    return new EstudianteId(UUID.randomUUID());
  }

  /**
   * No expone el identificador en los registros de diagnóstico (Requisito 7.2 / I5, Ley 1581 de
   * 2012): el avance es un dato personal.
   */
  @Override
  public String toString() {
    return "EstudianteId";
  }
}
