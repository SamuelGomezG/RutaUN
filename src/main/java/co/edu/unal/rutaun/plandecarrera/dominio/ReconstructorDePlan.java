package co.edu.unal.rutaun.plandecarrera.dominio;

import co.edu.unal.rutaun.plandecarrera.Plan;

/** Reconstruye un {@link Plan} a partir de sus vectores de semestre, bloque y asignación. */
final class ReconstructorDePlan {

  private ReconstructorDePlan() {}

  public static Plan reconstruir(
      ModeloDeCalculo modelo, int[] semestre, int[] bloque, int[] asignacionBase) {
    final int n = modelo.cantidadMaterias();
    int k = 0;
    for (int valor : semestre) {
      k = Math.max(k, valor);
    }
    for (int s = 1; s < bloque.length; s++) {
      if (bloque[s] > 0) {
        k = Math.max(k, s);
      }
    }
    if (bloque.length != k + 1) {
      bloque = java.util.Arrays.copyOf(bloque, k + 1);
    }
    int[] asignacion = asignacionBase.clone();
    int[] creditosPorSemestre = new int[k + 1];
    int marcados = 0;
    int creditosOptativas = 0;
    for (int s = 1; s <= k; s++) {
      creditosPorSemestre[s] = bloque[s];
      if (creditosPorSemestre[s] < modelo.minimoPorPeriodo()) {
        marcados++;
      }
    }
    for (int i = 0; i < n; i++) {
      if (semestre[i] <= 0) {
        continue;
      }
      if (asignacion[i] < 0) {
        int[] grupos = modelo.gruposDeMateria(i);
        if (grupos.length > 0) {
          asignacion[i] = grupos[0];
        }
      }
      creditosPorSemestre[semestre[i]] += modelo.creditos(i);
      if (!modelo.requeridas().contiene(i)) {
        creditosOptativas += modelo.creditos(i);
      }
    }
    marcados = 0;
    for (int s = 1; s <= k; s++) {
      if (creditosPorSemestre[s] < modelo.minimoPorPeriodo()) {
        marcados++;
      }
    }
    return new Plan(
        k, semestre, asignacion, bloque, marcados, creditosOptativas, creditosPorSemestre);
  }
}
