package co.edu.unal.rutaun.plandecarrera;

/** Tope de carga: límite de créditos y de materias, cualquiera puede ser «sin límite». */
public record Tope(String id, Integer creditos, Integer materias) {

  /**
   * Crea el tope; cada límite es positivo o nulo (sin límite).
   *
   * @param id identificador del tope
   * @param creditos máximo de créditos por semestre, o nulo
   * @param materias máximo de materias por semestre, o nulo
   */
  public Tope {
    if (creditos != null && creditos <= 0) {
      throw new IllegalArgumentException("El tope de créditos debe ser positivo: " + creditos);
    }
    if (materias != null && materias <= 0) {
      throw new IllegalArgumentException("El tope de materias debe ser positivo: " + materias);
    }
  }

  /** Límite de créditos por semestre. */
  public int limiteCreditos() {
    return creditos == null ? Integer.MAX_VALUE : creditos;
  }

  /** Límite de materias por semestre. */
  public int limiteMaterias() {
    return materias == null ? Integer.MAX_VALUE : materias;
  }

  /** Si el tope tiene límite de créditos. */
  public boolean tieneLimiteCreditos() {
    return creditos != null;
  }

  /** Si el tope tiene límite de materias. */
  public boolean tieneLimiteMaterias() {
    return materias != null;
  }

  @Override
  public String toString() {
    return id
        + " ("
        + (creditos == null ? "sin límite" : creditos)
        + " cr., "
        + (materias == null ? "sin límite" : materias)
        + " mat.)";
  }
}
