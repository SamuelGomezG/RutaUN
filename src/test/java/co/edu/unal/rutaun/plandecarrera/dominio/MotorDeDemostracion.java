package co.edu.unal.rutaun.plandecarrera.dominio;

import co.edu.unal.rutaun.plandecarrera.ResultadoCalculo;
import co.edu.unal.rutaun.plandecarrera.Tope;
import java.nio.file.Path;
import java.util.NoSuchElementException;

/**
 * Construye el motor con los datos sintéticos de la demostración y lo ejecuta. Es soporte de las
 * pruebas y de {@code DemostracionDelCalculo}; no forma parte de la API de la aplicación.
 */
public final class MotorDeDemostracion {

  private static final Path DATOS = Path.of("src/test/resources/plandecarrera");

  private MotorDeDemostracion() {}

  /**
   * Ejecuta un escenario y un tope de los datos de prueba.
   *
   * @param idEscenario identificador del escenario, por ejemplo «E1»
   * @param idTope identificador del tope, por ejemplo «T2»
   * @param plazoMs plazo del cálculo en milisegundos
   * @return el resultado del cálculo
   */
  public static ResultadoCalculo calcular(String idEscenario, String idTope, long plazoMs) {
    ModelosJson.MallaJson malla = LectorDeMalla.leer(DATOS.resolve("malla-sistemas.json"));
    ModelosJson.EscenariosJson escenarios =
        LectorDeMalla.leerEscenarios(DATOS.resolve("escenarios.json"));
    ModelosJson.EscenarioJson escenario =
        escenarios.escenarios().stream()
            .filter(candidato -> candidato.id().equals(idEscenario))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("no existe el escenario " + idEscenario));
    ModelosJson.TopeJson datosTope =
        escenarios.topes().stream()
            .filter(candidato -> candidato.id().equals(idTope))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("no existe el tope " + idTope));
    Tope tope = new Tope(datosTope.id(), datosTope.creditos(), datosTope.materias());
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    return new CalculoDelPlanPorFijacionSucesiva(modelo, escenario, tope, new Cancelacion(plazoMs))
        .calcular();
  }
}
