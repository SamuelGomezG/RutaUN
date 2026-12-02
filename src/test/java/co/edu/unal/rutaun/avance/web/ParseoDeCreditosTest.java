package co.edu.unal.rutaun.avance.web;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unal.rutaun.avance.web.ResultadoDeParseo.Invalido;
import co.edu.unal.rutaun.avance.web.ResultadoDeParseo.Valido;
import co.edu.unal.rutaun.compartido.Creditos;
import org.junit.jupiter.api.Test;

/**
 * Prueba unitaria directa del parser de créditos de libre elección (sin MockMvc), única fuente de
 * la validación de la extensión UC03 4a (Requisito 2, 8.1). Datos sintéticos; nunca datos
 * personales reales (Requisito 7.3 / I5).
 */
class ParseoDeCreditosTest {

  @Test
  void uc03_ext4a_creditosNegativoDecimalVacioTextoSeRechazan() {
    // Los cuatro casos inválidos de la extensión 4a se rechazan con el mismo mensaje de campo.
    assertThat(ParseoDeCreditos.parsear("-3"))
        .isInstanceOfSatisfying(
            Invalido.class,
            invalido ->
                assertThat(invalido.mensaje()).isEqualTo(ParseoDeCreditos.MENSAJE_INVALIDO));
    assertThat(ParseoDeCreditos.parsear("3.5"))
        .isInstanceOfSatisfying(
            Invalido.class,
            invalido ->
                assertThat(invalido.mensaje()).isEqualTo(ParseoDeCreditos.MENSAJE_INVALIDO));
    assertThat(ParseoDeCreditos.parsear(""))
        .isInstanceOfSatisfying(
            Invalido.class,
            invalido ->
                assertThat(invalido.mensaje()).isEqualTo(ParseoDeCreditos.MENSAJE_INVALIDO));
    assertThat(ParseoDeCreditos.parsear("abc"))
        .isInstanceOfSatisfying(
            Invalido.class,
            invalido ->
                assertThat(invalido.mensaje()).isEqualTo(ParseoDeCreditos.MENSAJE_INVALIDO));

    // Un entero mayor o igual a 0 se acepta como Creditos válido (Requisito 2.3).
    assertThat(ParseoDeCreditos.parsear("12"))
        .isInstanceOfSatisfying(
            Valido.class, valido -> assertThat(valido.creditos()).isEqualTo(new Creditos(12)));
  }
}
