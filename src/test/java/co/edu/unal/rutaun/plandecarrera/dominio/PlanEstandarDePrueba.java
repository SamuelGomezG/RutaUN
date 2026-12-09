package co.edu.unal.rutaun.plandecarrera.dominio;

import co.edu.unal.rutaun.plandecarrera.Plan;
import java.util.List;

/** Plan de la malla estándar y sus mutaciones, solo para las pruebas. */
final class PlanEstandarDePrueba {

  private PlanEstandarDePrueba() {}

  private static final List<List<String>> SEMESTRES =
      List.of(
          List.of("1000004", "2025975", "2015734", "2016703"),
          List.of("1000019", "1000005", "1000003", "2016375"),
          List.of("1000017", "1000006", "2025963", "2016353", "2016698"),
          List.of("1000013", "2015703", "2025964", "2016699", "2016697"),
          List.of("2025970", "2015702", "2025967", "2016701", "2015174"),
          List.of("2025971", "2025982", "2015970", "2016702", "2016696", "2016707"),
          List.of("2025969", "2025983", "2025994", "2016716", "2025995", "2025966"),
          List.of("2024045", "2016722", "2025972", "2025960"),
          List.of(),
          List.of("2016843"));

  private static final int[] BLOQUES = {0, 5, 0, 0, 0, 0, 0, 0, 0, 16, 12};

  public static Plan adaptado(ModeloDeCalculo modelo) {
    final int n = modelo.cantidadMaterias();
    int[] semestre = new int[n];
    java.util.Arrays.fill(semestre, -1);
    for (int s = 0; s < SEMESTRES.size(); s++) {
      for (String codigo : SEMESTRES.get(s)) {
        Integer indice = modelo.indiceDe(codigo);
        if (indice == null) {
          throw new IllegalArgumentException("Código del plan estándar desconocido: " + codigo);
        }
        semestre[indice] = s + 1;
      }
    }
    return ReconstructorDePlan.reconstruir(
        modelo, semestre, BLOQUES.clone(), modelo.asignacionInicial());
  }

  public static Plan intercambiar(
      ModeloDeCalculo modelo, Plan base, String codigoA, String codigoB) {
    int[] semestre = base.semestrePorMateria().clone();
    int a = indice(modelo, codigoA);
    int b = indice(modelo, codigoB);
    int temporal = semestre[a];
    semestre[a] = semestre[b];
    semestre[b] = temporal;
    return ReconstructorDePlan.reconstruir(
        modelo, semestre, base.bloquePorSemestre().clone(), base.asignacion());
  }

  public static Plan quitarYAgregarBloque(
      ModeloDeCalculo modelo, Plan base, String codigoQuitado, int semestre, int creditosExtra) {
    int[] semestrePorMateria = base.semestrePorMateria().clone();
    int[] bloque = base.bloquePorSemestre().clone();
    semestrePorMateria[indice(modelo, codigoQuitado)] = -1;
    bloque[semestre] += creditosExtra;
    return ReconstructorDePlan.reconstruir(modelo, semestrePorMateria, bloque, base.asignacion());
  }

  private static int indice(ModeloDeCalculo modelo, String codigo) {
    Integer indice = modelo.indiceDe(codigo);
    if (indice == null) {
      throw new IllegalArgumentException("Código desconocido: " + codigo);
    }
    return indice;
  }
}
