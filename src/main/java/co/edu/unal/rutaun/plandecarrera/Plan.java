package co.edu.unal.rutaun.plandecarrera;

import java.util.Arrays;

/** Plan encontrado: semestre de cada materia, bloque de libre elección y métricas de desempate. */
public final class Plan {

  private final int semestres;
  private final int[] semestrePorMateria;
  private final int[] asignacion;
  private final int[] bloquePorSemestre;
  private final int marcados;
  private final int creditosOptativas;
  private final int[] creditosPorSemestre;

  /**
   * Crea el plan con sus vectores por materia y por semestre.
   *
   * @param semestres número de semestres del plan
   * @param semestrePorMateria semestre de cada materia; -1 si no va en el plan
   * @param asignacion optativa elegida para cada grupo
   * @param bloquePorSemestre créditos de libre elección por semestre
   * @param marcados semestres con marca de autorización
   * @param creditosOptativas créditos de optativas elegidas no fijadas
   * @param creditosPorSemestre créditos matriculados en cada semestre
   */
  public Plan(
      int semestres,
      int[] semestrePorMateria,
      int[] asignacion,
      int[] bloquePorSemestre,
      int marcados,
      int creditosOptativas,
      int[] creditosPorSemestre) {
    this.semestres = semestres;
    this.semestrePorMateria = semestrePorMateria.clone();
    this.asignacion = asignacion.clone();
    this.bloquePorSemestre = bloquePorSemestre.clone();
    this.marcados = marcados;
    this.creditosOptativas = creditosOptativas;
    this.creditosPorSemestre = creditosPorSemestre.clone();
  }

  /** Número de semestres del plan. */
  public int k() {
    return semestres;
  }

  /** Semestre de cada materia; -1 si la materia no va en el plan. */
  public int[] semestrePorMateria() {
    return semestrePorMateria.clone();
  }

  /** Optativa elegida para cada grupo. */
  public int[] asignacion() {
    return asignacion.clone();
  }

  /** Créditos de libre elección por semestre. */
  public int[] bloquePorSemestre() {
    return bloquePorSemestre.clone();
  }

  /** Semestres con marca de autorización. */
  public int marcados() {
    return marcados;
  }

  /** Créditos de optativas elegidas no fijadas. */
  public int creditosOptativas() {
    return creditosOptativas;
  }

  /** Créditos matriculados en cada semestre. */
  public int[] creditosPorSemestre() {
    return creditosPorSemestre.clone();
  }

  /** Semestre de una materia, por índice del modelo. */
  public int semestre(int materia) {
    return semestrePorMateria[materia];
  }

  /** Huella estable del plan para las pruebas de determinismo. */
  public int huella() {
    int resultado = 31 * semestres + Arrays.hashCode(semestrePorMateria);
    resultado = 31 * resultado + Arrays.hashCode(bloquePorSemestre);
    resultado = 31 * resultado + Arrays.hashCode(asignacion);
    resultado = 31 * resultado + marcados;
    return 31 * resultado + creditosOptativas;
  }
}
