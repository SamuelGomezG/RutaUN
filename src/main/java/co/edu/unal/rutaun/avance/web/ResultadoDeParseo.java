package co.edu.unal.rutaun.avance.web;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;

/**
 * Resultado sellado de parsear el texto de un campo de créditos de libre elección (UC03 ext. 4a).
 * El controlador hace un {@code switch} exhaustivo sobre él: si es {@link Valido}, invoca al
 * servicio con los {@link Creditos}; si es {@link Invalido}, señala el campo con el mensaje y
 * conserva el resto del formulario sin tocar el avance guardado (Requisito 2.1, 2.2).
 */
public sealed interface ResultadoDeParseo
    permits ResultadoDeParseo.Valido, ResultadoDeParseo.Invalido {

  /**
   * El texto era un entero mayor o igual a 0 y se convirtió en {@link Creditos}.
   *
   * @param creditos los créditos parseados; no null
   */
  record Valido(Creditos creditos) implements ResultadoDeParseo {

    /** Rechaza un valor nulo. */
    public Valido {
      ArgumentChecks.obligatorio(creditos, "creditos");
    }
  }

  /**
   * El texto era inválido (negativo, decimal, vacío o no numérico); trae el mensaje de campo.
   *
   * @param mensaje el mensaje que se señala en el campo; no vacío
   */
  record Invalido(String mensaje) implements ResultadoDeParseo {

    /** Rechaza un mensaje vacío. */
    public Invalido {
      ArgumentChecks.obligatorioNoVacio(mensaje, "mensaje");
    }
  }
}
