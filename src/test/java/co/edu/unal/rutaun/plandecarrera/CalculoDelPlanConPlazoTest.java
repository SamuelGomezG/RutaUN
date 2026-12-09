package co.edu.unal.rutaun.plandecarrera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class CalculoDelPlanConPlazoTest {

  @Test
  void s3_unCalculoQueTardaMasQueElPlazoDevuelveTiempoAgotado() {
    CalculoDelPlan lento =
        () -> {
          try {
            TimeUnit.SECONDS.sleep(10);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
          }
          return new ResultadoCalculo.SinPlanPosible("no debería llegar aquí");
        };
    long inicio = System.nanoTime();

    ResultadoCalculo resultado =
        new CalculoDelPlanConPlazo(lento, Duration.ofMillis(100)).calcular();

    long ms = (System.nanoTime() - inicio) / 1_000_000L;
    assertThat(resultado).isInstanceOf(ResultadoCalculo.TiempoAgotado.class);
    assertThat(ms).isLessThan(1_000);
  }

  @Test
  void tt08_unCalculoQueTerminaDentroDelPlazoDevuelveSuResultado() {
    ResultadoCalculo esperado = new ResultadoCalculo.SinPlanPosible("sin plan");

    ResultadoCalculo resultado =
        new CalculoDelPlanConPlazo(() -> esperado, Duration.ofSeconds(5)).calcular();

    assertThat(resultado).isSameAs(esperado);
  }

  @Test
  void tt08_elPlazoDebeSerPositivo() {
    CalculoDelPlan calculo = () -> new ResultadoCalculo.SinPlanPosible("sin plan");

    assertThatThrownBy(() -> new CalculoDelPlanConPlazo(calculo, Duration.ZERO))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("el plazo debe ser positivo");
    assertThatThrownBy(() -> new CalculoDelPlanConPlazo(calculo, Duration.ofSeconds(-1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("el plazo debe ser positivo");
    assertThatThrownBy(() -> new CalculoDelPlanConPlazo(calculo, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("el plazo debe ser positivo");
  }
}
