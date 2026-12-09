package co.edu.unal.rutaun.plandecarrera.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unal.rutaun.plandecarrera.Plan;
import co.edu.unal.rutaun.plandecarrera.Tope;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VerificadorDePlanTest {

  private static ModeloDeCalculo modelo;
  private static Tope t2;

  @BeforeAll
  static void cargar() {
    Path datos = Path.of("src/test/resources/plandecarrera");
    ModelosJson.MallaJson malla = LectorDeMalla.leer(datos.resolve("malla-sistemas.json"));
    modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    t2 = new Tope("T2", 18, 6);
  }

  @Test
  void tt08_aceptaLaMallaEstandarAdaptada() {
    Plan plan = PlanEstandarDePrueba.adaptado(modelo);
    assertThat(verificar(plan)).isEmpty();
  }

  @Test
  void tt08_rechazaElIntercambioDeRedesYEstructuras() {
    Plan plan =
        PlanEstandarDePrueba.intercambiar(
            modelo, PlanEstandarDePrueba.adaptado(modelo), "2025967", "2016699");
    assertThat(verificar(plan)).anyMatch(error -> error.contains("Prerrequisito"));
  }

  @Test
  void tt08_rechazaElTallerAntesDeLaHabilitacion() {
    Plan plan =
        PlanEstandarDePrueba.intercambiar(
            modelo, PlanEstandarDePrueba.adaptado(modelo), "2024045", "2015970");
    List<String> errores = verificar(plan);
    assertThat(errores).anyMatch(error -> error.contains("Habilitación"));
    assertThat(errores).allMatch(error -> error.contains("Habilitación"));
  }

  @Test
  void tt08_rechazaQuitarComputacionVisual() {
    Plan plan =
        PlanEstandarDePrueba.quitarYAgregarBloque(
            modelo, PlanEstandarDePrueba.adaptado(modelo), "2025960", 8, 3);
    List<String> errores = verificar(plan);
    assertThat(errores).anyMatch(error -> error.contains("cubrir"));
    assertThat(errores).anyMatch(error -> error.contains("bloques"));
  }

  private static List<String> verificar(Plan plan) {
    return new VerificadorDePlan(modelo)
        .verificar(plan, new ConjuntoDeMaterias(modelo.cantidadMaterias()), 33, t2);
  }
}
