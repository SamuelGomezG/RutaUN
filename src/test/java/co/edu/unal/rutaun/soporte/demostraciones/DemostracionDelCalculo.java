package co.edu.unal.rutaun.soporte.demostraciones;

import co.edu.unal.rutaun.plandecarrera.Plan;
import co.edu.unal.rutaun.plandecarrera.ResultadoCalculo;
import co.edu.unal.rutaun.plandecarrera.dominio.MotorDeDemostracion;

/**
 * Demostración ejecutable de TT-08 (#174): el motor de la aplicación calcula el mismo plan que el
 * spike con los datos de E1/T2 y E0/T3, y la huella coincide con {@code
 * spikes/tt-05-motor/resultados/}. No necesita Spring ni base de datos.
 *
 * <p>Se ejecuta desde la raíz del repositorio con el classpath de pruebas, porque el lector de los
 * datos usa Jackson:
 *
 * <pre>{@code
 * ./mvnw -q test-compile
 * ./mvnw -q dependency:build-classpath -Dmdep.outputFile=target/classpath.txt
 * java -cp "target/classes:target/test-classes:$(cat target/classpath.txt)" \
 *     co.edu.unal.rutaun.soporte.demostraciones.DemostracionDelCalculo
 * }</pre>
 */
public final class DemostracionDelCalculo {

  private static final long PLAZO_MS = 30_000;

  private DemostracionDelCalculo() {}

  /**
   * Ejecuta la demostración.
   *
   * @param args no se usan
   */
  public static void main(String[] args) {
    mostrar("E1", "T2", -516556724);
    mostrar("E0", "T3", 2138272912);
  }

  private static void mostrar(String escenario, String tope, int huellaEsperada) {
    long inicio = System.nanoTime();
    ResultadoCalculo resultado = MotorDeDemostracion.calcular(escenario, tope, PLAZO_MS);
    long ms = (System.nanoTime() - inicio) / 1_000_000L;
    switch (resultado) {
      case ResultadoCalculo.Calculado calculado -> {
        Plan plan = calculado.plan();
        System.out.printf(
            "%s/%s: k=%d, huella=%d (esperada %d), %d ms, c4Aplicado=%s, c4PorRescate=%s%n",
            escenario,
            tope,
            plan.k(),
            plan.huella(),
            huellaEsperada,
            ms,
            calculado.c4Aplicado(),
            calculado.c4PorRescate());
        if (plan.huella() != huellaEsperada) {
          throw new IllegalStateException("la huella no coincide con la del spike");
        }
      }
      case ResultadoCalculo.TiempoAgotado agotado ->
          System.out.printf("%s/%s: tiempo agotado a los %d ms%n", escenario, tope, agotado.ms());
      case ResultadoCalculo.SinPlanPosible sinPlan ->
          System.out.printf("%s/%s: sin plan posible: %s%n", escenario, tope, sinPlan.motivo());
      case ResultadoCalculo.NoCalculado noCalculado ->
          System.out.printf("%s/%s: no calculado: %s%n", escenario, tope, noCalculado.causa());
    }
  }
}
