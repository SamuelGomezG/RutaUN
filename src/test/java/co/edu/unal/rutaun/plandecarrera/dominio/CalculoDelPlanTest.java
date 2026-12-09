package co.edu.unal.rutaun.plandecarrera.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unal.rutaun.plandecarrera.CalculoDelPlanConPlazo;
import co.edu.unal.rutaun.plandecarrera.Plan;
import co.edu.unal.rutaun.plandecarrera.ResultadoCalculo;
import co.edu.unal.rutaun.plandecarrera.Tope;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculoDelPlanTest {

  private static ModelosJson.MallaJson malla;
  private static ModelosJson.EscenariosJson escenarios;

  @BeforeAll
  static void cargar() {
    Path datos = Path.of("src/test/resources/plandecarrera");
    malla = LectorDeMalla.leer(datos.resolve("malla-sistemas.json"));
    escenarios = LectorDeMalla.leerEscenarios(datos.resolve("escenarios.json"));
  }

  @Test
  void tt08_e0ConT2TieneDiezSemestres() {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    ModelosJson.EscenarioJson e0 = escenario("E0");
    Tope t2 = tope("T2");
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(modelo, e0, t2, new Cancelacion(30_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    Plan plan = ((ResultadoCalculo.Calculado) resultado).plan();
    assertThat(plan.k()).isEqualTo(10);
    assertThat(plan.creditosOptativas()).isEqualTo(78);
    assertThat(
            new VerificadorDePlan(modelo).verificar(plan, calculo.a0(), calculo.libreInicial(), t2))
        .isEmpty();
    assertThat(plan.semestre(modelo.indiceDe("2016843"))).isPositive();
    assertThat(plan.semestre(modelo.indiceDe("2016498"))).isEqualTo(-1);
    assertThat(plan.semestre(modelo.indiceDe("2016492"))).isEqualTo(-1);
    assertThat(modelo.indiceDe("2025968")).isNull();
  }

  @Test
  void tt08_e1ConT2TieneOchoSemestres() {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    ModelosJson.EscenarioJson e1 = escenario("E1");
    Tope t2 = tope("T2");
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(modelo, e1, t2, new Cancelacion(30_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    Plan plan = ((ResultadoCalculo.Calculado) resultado).plan();
    assertThat(plan.k()).isEqualTo(8);
    assertThat(
            new VerificadorDePlan(modelo).verificar(plan, calculo.a0(), calculo.libreInicial(), t2))
        .isEmpty();
  }

  @Test
  void tt08_constructorSinSemestresSuficientesNoDevuelvePlan() {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    Tope t2 = tope("T2");
    Restricciones restricciones = new Restricciones(modelo.cantidadMaterias());
    restricciones.maxSemestres = 9;
    assertThat(
            ConstructorTestigo.construir(
                modelo,
                new ConjuntoDeMaterias(modelo.cantidadMaterias()),
                33,
                t2,
                restricciones,
                new Cancelacion(30_000)))
        .isNull();
  }

  @ParameterizedTest
  @CsvSource({"E0,T2,10", "E1,T1,7", "E1,T2,8", "E1,T4,9", "E2,T2,4", "E3,T2,1", "E4,T2,8"})
  void tt08_elPlanFinalTieneLosSemestresDeLaCota(String idEscenario, String idTope, int semestres) {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario(idEscenario), tope(idTope), new Cancelacion(30_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    Plan plan = ((ResultadoCalculo.Calculado) resultado).plan();
    assertThat(plan.k()).isEqualTo(semestres);
  }

  /**
   * Con estos topes el constructor solo no reconstruía el plan tras fijar el criterio 4 y el motor
   * respondía «sin plan» (en UC01, la ext. 5b) aunque la búsqueda ya había hallado un plan con k
   * semestres. Ahora la vía de rescate lo calcula; k es el que fija la búsqueda de existencia.
   */
  @ParameterizedTest
  @CsvSource({"E0,T1,8", "E0,T3,14", "E2,T3,6", "E4,T3,11"})
  void tt08_topeHolgadoNoDiceSinPlan(String idEscenario, String idTope, int semestres) {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    Tope tope = tope(idTope);
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario(idEscenario), tope, new Cancelacion(30_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isNotInstanceOf(ResultadoCalculo.SinPlanPosible.class);
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    ResultadoCalculo.Calculado calculado = (ResultadoCalculo.Calculado) resultado;
    assertThat(calculado.plan().k()).isEqualTo(semestres);
    assertThat(calculado.c4PorRescate()).isTrue();
    assertThat(
            new VerificadorDePlan(modelo)
                .verificar(calculado.plan(), calculo.a0(), calculo.libreInicial(), tope))
        .isEmpty();
  }

  /**
   * En los casos curados el constructor ya resolvía el criterio 4: la vía de rescate no debe
   * intervenir ni cambiar el plan. Las huellas son las del motor anterior a la vía de rescate.
   */
  @ParameterizedTest
  @CsvSource({
    "E0,T2,922220668",
    "E1,T1,1434506510",
    "E1,T2,-516556724",
    "E1,T4,-1575459898",
    "E2,T2,-909313792",
    "E3,T2,-1743141566",
    "E4,T2,197830764"
  })
  void tt08_c4SeAplicaEnLosCasosCurados(String idEscenario, String idTope, int huella) {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario(idEscenario), tope(idTope), new Cancelacion(30_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    ResultadoCalculo.Calculado calculado = (ResultadoCalculo.Calculado) resultado;
    assertThat(calculado.c4Aplicado()).isTrue();
    assertThat(calculado.c4PorRescate()).isFalse();
    assertThat(calculado.plan().huella()).isEqualTo(huella);
  }

  @ParameterizedTest
  @CsvSource({
    "E0,T1", "E0,T2", "E0,T3", "E1,T1", "E1,T2", "E1,T4", "E2,T2", "E2,T3", "E3,T2", "E4,T2",
    "E4,T3"
  })
  void tt08_todoPlanCalculadoPasaElVerificador(String idEscenario, String idTope) {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    Tope tope = tope(idTope);
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario(idEscenario), tope, new Cancelacion(30_000));

    ResultadoCalculo resultado = calculo.calcular();

    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    ResultadoCalculo.Calculado calculado = (ResultadoCalculo.Calculado) resultado;
    assertThat(
            new VerificadorDePlan(modelo)
                .verificar(calculado.plan(), calculo.a0(), calculo.libreInicial(), tope))
        .isEmpty();
  }

  @Test
  void s3_plazoVencidoDevuelveTiempoAgotado() {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario("E0"), tope("T2"), new Cancelacion(0));
    assertThat(calculo.calcular()).isInstanceOf(ResultadoCalculo.TiempoAgotado.class);
  }

  @Test
  void s3_cancelacionRespetaElPlazo() {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario("E0"), tope("T5"), new Cancelacion(2_000));
    long inicio = System.nanoTime();
    ResultadoCalculo resultado = calculo.calcular();
    long ms = (System.nanoTime() - inicio) / 1_000_000L;
    assertThat(resultado).isInstanceOf(ResultadoCalculo.TiempoAgotado.class);
    assertThat(ms).isLessThan(2_500L);
  }

  @Test
  void s3_elPlazoDeDosSegundosSeRespetaConLaEnvoltura() {
    ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario("E0"), tope("T5"), new Cancelacion(2_000));
    long inicio = System.nanoTime();
    ResultadoCalculo resultado =
        new CalculoDelPlanConPlazo(calculo, Duration.ofSeconds(2)).calcular();
    long ms = (System.nanoTime() - inicio) / 1_000_000L;
    assertThat(resultado).isInstanceOf(ResultadoCalculo.TiempoAgotado.class);
    assertThat(ms).isLessThan(2_500L);
  }

  @Test
  void tt08_correquisitoDeUnSemestrePosteriorNoQuedaDespues() {
    // 1000017 (semestre sugerido 3) exige 2016699 (semestre sugerido 4): un plan que ponga cada
    // materia en su semestre sugerido o la ordene por su número de semestre las separaría.
    ModeloDeCalculo modelo = modeloDe(variante("C2"));
    Tope t2 = tope("T2");
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(modelo, escenario("E1"), t2, new Cancelacion(30_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    Plan plan = ((ResultadoCalculo.Calculado) resultado).plan();
    assertThat(plan.semestre(modelo.indiceDe("2016699")))
        .isPositive()
        .isLessThanOrEqualTo(plan.semestre(modelo.indiceDe("1000017")));
    assertThat(
            new VerificadorDePlan(modelo).verificar(plan, calculo.a0(), calculo.libreInicial(), t2))
        .isEmpty();
  }

  @Test
  void tt08_correquisitosEncadenadosNoCiclan() {
    ModeloDeCalculo modelo = modeloDe(variante("CC"));
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario("E1"), tope("T2"), new Cancelacion(10_000));
    long inicio = System.nanoTime();
    ResultadoCalculo resultado = calculo.calcular();
    long ms = (System.nanoTime() - inicio) / 1_000_000L;
    assertThat(resultado).isNotInstanceOf(ResultadoCalculo.TiempoAgotado.class);
    assertThat(ms).isLessThan(1_000L);
  }

  @Test
  void tt08_correquisitosEncadenadosRespetanElOrden() {
    ModeloDeCalculo modelo = modeloDe(variante("CC"));
    Tope t2 = tope("T2");
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(modelo, escenario("E1"), t2, new Cancelacion(10_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    Plan plan = ((ResultadoCalculo.Calculado) resultado).plan();
    assertThat(
            new VerificadorDePlan(modelo).verificar(plan, calculo.a0(), calculo.libreInicial(), t2))
        .isEmpty();
    // 1000017 exige 2016699 y 2016699 exige 2016697: cada una va con su correquisito o después.
    int cabeza = plan.semestre(modelo.indiceDe("1000017"));
    int medio = plan.semestre(modelo.indiceDe("2016699"));
    int cola = plan.semestre(modelo.indiceDe("2016697"));
    assertThat(cola).isPositive().isLessThanOrEqualTo(medio);
    assertThat(medio).isLessThanOrEqualTo(cabeza);
  }

  @Test
  void tt08_cicloDePrerrequisitosNoTieneCamino() {
    // 2016699 exige 2025967, que ya exigía 2016699: antes el cálculo se caía con
    // StackOverflowError.
    ModeloDeCalculo modelo = modeloDe(variante("IMP"));
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(
            modelo, escenario("E1"), tope("T2"), new Cancelacion(10_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.SinPlanPosible.class);
    String motivo = ((ResultadoCalculo.SinPlanPosible) resultado).motivo();
    assertThat(motivo).containsAnyOf("2016699", "2025967");
    assertThat(motivo).contains("no se puede alcanzar");
  }

  @Test
  void tt08_cicloConSalidaPorOTienePlan() {
    // 2016699 exige (2025967 o 2016353): el ciclo existe, pero 2016353 es la salida. Si se
    // memorizara un infinito falso para 2025967, la cota diría «sin plan».
    ModeloDeCalculo modelo = modeloDe(variante("ESC"));
    Tope t2 = tope("T2");
    CalculoDelPlanPorFijacionSucesiva calculo =
        new CalculoDelPlanPorFijacionSucesiva(modelo, escenario("E1"), t2, new Cancelacion(10_000));
    ResultadoCalculo resultado = calculo.calcular();
    assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
    Plan plan = ((ResultadoCalculo.Calculado) resultado).plan();
    assertThat(
            new VerificadorDePlan(modelo).verificar(plan, calculo.a0(), calculo.libreInicial(), t2))
        .isEmpty();
    assertThat(plan.semestre(modelo.indiceDe("2016353")))
        .isPositive()
        .isLessThan(plan.semestre(modelo.indiceDe("2016699")));
  }

  @Test
  void tt08_determinismoRepiteElMismoPlan() {
    ModelosJson.EscenarioJson e1 = escenario("E1");
    Tope t2 = tope("T2");
    Plan primero = null;
    for (int i = 0; i < 20; i++) {
      ModeloDeCalculo modelo = new ModeloDeCalculo(malla, ModeloDeCalculo.Configuracion.vacia());
      CalculoDelPlanPorFijacionSucesiva calculo =
          new CalculoDelPlanPorFijacionSucesiva(modelo, e1, t2, new Cancelacion(30_000));
      ResultadoCalculo resultado = calculo.calcular();
      assertThat(resultado).isInstanceOf(ResultadoCalculo.Calculado.class);
      Plan actual = ((ResultadoCalculo.Calculado) resultado).plan();
      if (primero == null) {
        primero = actual;
      } else {
        assertThat(actual.semestrePorMateria()).containsExactly(primero.semestrePorMateria());
        assertThat(actual.bloquePorSemestre()).containsExactly(primero.bloquePorSemestre());
        assertThat(actual.asignacion()).containsExactly(primero.asignacion());
        assertThat(actual.creditosPorSemestre()).containsExactly(primero.creditosPorSemestre());
        assertThat(actual.marcados()).isEqualTo(primero.marcados());
        assertThat(actual.creditosOptativas()).isEqualTo(primero.creditosOptativas());
      }
    }
  }

  private static ModelosJson.EscenarioJson escenario(String id) {
    return escenarios.escenarios().stream()
        .filter(e -> e.id().equals(id))
        .findFirst()
        .orElseThrow();
  }

  private static ModeloDeCalculo modeloDe(ModelosJson.VarianteJson variante) {
    return new ModeloDeCalculo(
        malla,
        new ModeloDeCalculo.Configuracion(
            variante.fijadas(), variante.prerrequisitos(), variante.correquisitos()));
  }

  private static ModelosJson.VarianteJson variante(String id) {
    return escenarios.variantes().stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow();
  }

  private static Tope tope(String id) {
    ModelosJson.TopeJson tope =
        escenarios.topes().stream().filter(t -> t.id().equals(id)).findFirst().orElseThrow();
    return new Tope(tope.id(), tope.creditos(), tope.materias());
  }
}
