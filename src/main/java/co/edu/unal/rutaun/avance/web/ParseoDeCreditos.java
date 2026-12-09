package co.edu.unal.rutaun.avance.web;

import co.edu.unal.rutaun.compartido.Creditos;

/**
 * Parsea el texto de un campo de créditos de libre elección a un {@link Creditos} válido o a un
 * error de validación, sin depender de ningún framework (así una prueba JUnit directa lo ejercita
 * sin MockMvc). Es la <strong>única fuente</strong> de la validación de la extensión UC03 4a
 * (Requisito 2): el controlador de la capa web solo lo invoca, y los tres POST (aprobados, en curso
 * y materia fuera de la malla) reutilizan este mismo parser (Requisito 6.2).
 *
 * <p>Rechaza negativo, decimal, vacío y texto no numérico, siempre con el mismo mensaje de campo.
 * {@link Creditos} ya rechaza los negativos; este parser rechaza además decimal, vacío y texto, y
 * mapea el caso negativo al mismo mensaje para que las cuatro entradas inválidas den una respuesta
 * uniforme (Requisito 2.1, 2.3).
 */
public final class ParseoDeCreditos {

  /** Mensaje de campo que se señala ante cualquier valor inválido (UC03 ext. 4a, Requisito 2.1). */
  public static final String MENSAJE_INVALIDO = "se requiere un entero mayor o igual a 0";

  private ParseoDeCreditos() {}

  /**
   * Convierte el texto de un campo de créditos en un {@link ResultadoDeParseo}.
   *
   * @param texto el valor del campo tal como lo escribió el estudiante; puede ser null
   * @return {@link ResultadoDeParseo.Valido} con los {@link Creditos} si el texto es un entero
   *     mayor o igual a 0; {@link ResultadoDeParseo.Invalido} con {@link #MENSAJE_INVALIDO} si es
   *     negativo, decimal, vacío o no numérico
   */
  public static ResultadoDeParseo parsear(String texto) {
    if (texto == null || texto.isBlank()) {
      return new ResultadoDeParseo.Invalido(MENSAJE_INVALIDO);
    }
    int valor;
    try {
      valor = Integer.parseInt(texto.trim());
    } catch (NumberFormatException decimalVacioOTexto) {
      return new ResultadoDeParseo.Invalido(MENSAJE_INVALIDO);
    }
    try {
      return new ResultadoDeParseo.Valido(new Creditos(valor));
    } catch (IllegalArgumentException negativo) {
      return new ResultadoDeParseo.Invalido(MENSAJE_INVALIDO);
    }
  }
}
