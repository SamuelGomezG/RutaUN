package co.edu.unal.rutaun.plandecarrera;

/** Contadores de una búsqueda. */
public final class Metricas {

  private long nodos;
  private long tamanoMemoizacion;
  private long llamadasExistencia;
  private boolean cancelada;

  /** Vista de solo lectura para quien informa las mediciones. */
  public record Instantanea(
      long nodos, long tamanoMemoizacion, long llamadasExistencia, boolean cancelada) {}

  /** Deja los contadores en cero. */
  public void reiniciar() {
    nodos = 0;
    tamanoMemoizacion = 0;
    llamadasExistencia = 0;
    cancelada = false;
  }

  /** Cuenta un nodo expandido. */
  public void registrarNodo() {
    nodos++;
  }

  /** Cuenta una llamada al oráculo de existencia. */
  public void registrarLlamada() {
    llamadasExistencia++;
  }

  /** Guarda el mayor tamaño alcanzado por la memoización. */
  public void registrarMemoizacion(long tamano) {
    tamanoMemoizacion = Math.max(tamanoMemoizacion, tamano);
  }

  /** Marca la búsqueda como cancelada. */
  public void marcarCancelada() {
    cancelada = true;
  }

  /** Vista de solo lectura de los contadores. */
  public Instantanea instantanea() {
    return new Instantanea(nodos, tamanoMemoizacion, llamadasExistencia, cancelada);
  }

  /** Copia independiente de los contadores. */
  public Metricas copia() {
    Metricas copia = new Metricas();
    copia.nodos = nodos;
    copia.tamanoMemoizacion = tamanoMemoizacion;
    copia.llamadasExistencia = llamadasExistencia;
    copia.cancelada = cancelada;
    return copia;
  }

  /** Suma los contadores de otra medición. */
  public void sumar(Metricas otra) {
    nodos += otra.nodos;
    tamanoMemoizacion = Math.max(tamanoMemoizacion, otra.tamanoMemoizacion);
    llamadasExistencia += otra.llamadasExistencia;
    cancelada |= otra.cancelada;
  }
}
