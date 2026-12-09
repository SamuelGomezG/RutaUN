package co.edu.unal.rutaun.plandecarrera;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Envuelve un cálculo con el plazo de S3: 30 segundos por omisión. La tarea corre en un hilo
 * virtual y, si vence el plazo, devuelve {@link ResultadoCalculo.TiempoAgotado} en vez de un plan
 * parcial (UC01 ext. 5a).
 */
public final class CalculoDelPlanConPlazo implements CalculoDelPlan {

  /** Plazo de S3: 30 segundos. */
  public static final Duration PLAZO_POR_OMISION = Duration.ofSeconds(30);

  private final CalculoDelPlan delegado;
  private final Duration plazo;

  /**
   * Crea el cálculo con el plazo de S3.
   *
   * @param delegado cálculo que se ejecuta
   */
  public CalculoDelPlanConPlazo(CalculoDelPlan delegado) {
    this(delegado, PLAZO_POR_OMISION);
  }

  /**
   * Crea el cálculo con un plazo propio.
   *
   * @param delegado cálculo que se ejecuta
   * @param plazo tiempo máximo de espera; debe ser positivo
   */
  public CalculoDelPlanConPlazo(CalculoDelPlan delegado, Duration plazo) {
    this.delegado = Objects.requireNonNull(delegado, "delegado no puede ser null");
    if (plazo == null || plazo.isZero() || plazo.isNegative()) {
      throw new IllegalArgumentException("el plazo debe ser positivo");
    }
    this.plazo = plazo;
  }

  /**
   * Ejecuta el cálculo y espera su resultado hasta el plazo.
   *
   * @return el resultado del cálculo o el plazo agotado
   */
  @Override
  public ResultadoCalculo calcular() {
    ExecutorService ejecutor = Executors.newVirtualThreadPerTaskExecutor();
    try {
      CompletableFuture<ResultadoCalculo> futuro =
          CompletableFuture.supplyAsync(delegado::calcular, ejecutor);
      try {
        return futuro.orTimeout(plazo.toMillis(), TimeUnit.MILLISECONDS).join();
      } catch (CompletionException e) {
        if (e.getCause() instanceof TimeoutException) {
          futuro.cancel(true);
          return new ResultadoCalculo.TiempoAgotado(new Metricas(), plazo.toMillis());
        }
        throw e;
      }
    } finally {
      ejecutor.shutdownNow();
    }
  }
}
