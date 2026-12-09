package co.edu.unal.rutaun.avance.web;

import co.edu.unal.rutaun.avance.aplicacion.EvaluacionDeExigenciaVista;
import co.edu.unal.rutaun.avance.aplicacion.LibreEleccionVista;
import co.edu.unal.rutaun.avance.aplicacion.RegistroDeLibreEleccion;
import co.edu.unal.rutaun.avance.aplicacion.RegistroDeLibreEleccionService;
import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Páginas de UC03-HU03 (#15): registrar los créditos de libre elección aprobados y en curso del
 * estudiante, más la materia fuera de la malla contada como libre elección. El {@code GET} muestra
 * el formulario con los créditos actuales (0 si aún no hay, Requisito 1.4) y el estado de excedente
 * derivado del avance guardado en cada render (Requisito 3.1). Cada {@code POST} aplica
 * Post/Redirect/Get: tras aplicarse, redirige al {@code GET} (convención PRG de AGENTS.md).
 *
 * <p>Los tres POST reutilizan {@link ParseoDeCreditos}: si el texto es inválido (negativo, decimal,
 * vacío o no numérico) señalan el campo con el mensaje y conservan el resto del formulario sin
 * invocar al servicio, de modo que el avance guardado no cambia (Requisitos 2.1, 2.2, 6.2). El
 * dueño del avance lo fija el puerto de identidad en el servicio, nunca la URL ni el formulario
 * (Requisito 7.1).
 */
@Controller
class AvanceDeLibreEleccionController {

  /** Ruta base del formulario de libre elección; cada POST redirige a esta (PRG). */
  private static final String RUTA = "/estudiante/avance/libre-eleccion";

  /** Vista Thymeleaf del formulario. */
  private static final String VISTA = "estudiante/libre-eleccion";

  private static final String REDIRECT = "redirect:" + RUTA;

  private final RegistroDeLibreEleccionService registro;

  AvanceDeLibreEleccionController(RegistroDeLibreEleccionService registro) {
    this.registro = ArgumentChecks.obligatorio(registro, "registro");
  }

  /**
   * Muestra el formulario con los créditos actuales (0 si aún no hay, Requisito 1.4), cuántos
   * faltan para la exigencia y el estado de excedente derivado del avance guardado (Requisito 3.1).
   * El excedente se evalúa en cada GET, no depende del flash de un POST previo; el flash solo
   * transmite el feedback de la acción recién ejecutada.
   */
  @GetMapping(RUTA)
  ModelAndView formulario() {
    LibreEleccionVista actual = registro.consultar();
    ModelAndView vista = new ModelAndView(VISTA);
    ponerEvaluacion(vista, actual.evaluacion());
    vista.addObject("creditosAprobados", actual.aprobados().valor());
    actual.enCurso().ifPresent(creditos -> vista.addObject("creditosEnCurso", creditos.valor()));
    actual
        .periodoEnCurso()
        .ifPresent(periodo -> vista.addObject("periodoEnCurso", periodo.toString()));
    actual.faltan().ifPresent(faltan -> vista.addObject("faltan", faltan.valor()));
    return vista;
  }

  /** Registra (reemplaza) los créditos de libre elección aprobados (Requisito 1.1). */
  @PostMapping(RUTA + "/aprobados")
  String registrarAprobados(
      @RequestParam(name = "creditosAprobados", required = false) String creditosAprobados,
      RedirectAttributes flash) {
    return switch (ParseoDeCreditos.parsear(creditosAprobados)) {
      case ResultadoDeParseo.Invalido invalido ->
          senalarCampo(flash, "creditosAprobados", creditosAprobados, invalido.mensaje());
      case ResultadoDeParseo.Valido valido -> aplicarRegistro(flash, valido.creditos(), false);
    };
  }

  /**
   * Registra (reemplaza) los créditos de libre elección en curso del periodo en curso (Requisito
   * 1.2, 5). Puede devolver {@link RegistroDeLibreEleccion.Bloqueado} si hay créditos en curso por
   * actualizar de un periodo anterior (Requisito 5.1, SUP-8).
   */
  @PostMapping(RUTA + "/en-curso")
  String registrarEnCurso(
      @RequestParam(name = "creditosEnCurso", required = false) String creditosEnCurso,
      RedirectAttributes flash) {
    return switch (ParseoDeCreditos.parsear(creditosEnCurso)) {
      case ResultadoDeParseo.Invalido invalido ->
          senalarCampo(flash, "creditosEnCurso", creditosEnCurso, invalido.mensaje());
      case ResultadoDeParseo.Valido valido -> aplicarRegistro(flash, valido.creditos(), true);
    };
  }

  /**
   * Suma los créditos de una materia cursada fuera de la malla y contada como libre elección a los
   * aprobados (Requisito 6.1). Es la única entrada que suma en vez de reemplazar.
   */
  @PostMapping(RUTA + "/materia-fuera-de-la-malla")
  String sumarMateriaFueraDeLaMalla(
      @RequestParam(name = "creditosMateriaFuera", required = false) String creditosMateriaFuera,
      RedirectAttributes flash) {
    return switch (ParseoDeCreditos.parsear(creditosMateriaFuera)) {
      case ResultadoDeParseo.Invalido invalido ->
          senalarCampo(flash, "creditosMateriaFuera", creditosMateriaFuera, invalido.mensaje());
      case ResultadoDeParseo.Valido valido -> {
        RegistroDeLibreEleccion resultado = registro.sumarMateriaFueraDeLaMalla(valido.creditos());
        yield interpretar(flash, resultado);
      }
    };
  }

  /**
   * Invoca al servicio (aprobados o en curso), interpreta el resultado sellado y redirige (PRG) al
   * GET.
   */
  private String aplicarRegistro(RedirectAttributes flash, Creditos creditos, boolean enCurso) {
    RegistroDeLibreEleccion resultado =
        enCurso ? registro.registrarEnCurso(creditos) : registro.registrarAprobados(creditos);
    return interpretar(flash, resultado);
  }

  /**
   * Interpreta el resultado sellado del servicio con un {@code switch} exhaustivo y pone el
   * feedback de la acción en el flash. No agrega la vista del excedente: esa se deriva en el GET
   * del avance guardado (Requisito 3.1).
   *
   * <ul>
   *   <li>{@code Registrado}: feedback «registrado», más el detalle de la evaluación de la acción.
   *   <li>{@code Bloqueado}: no se registró el en curso; informa que existen créditos de libre
   *       elección en curso por actualizar de un periodo anterior y que por eso no se puede
   *       registrar la libre elección en curso del periodo, remitiendo la resolución a otra
   *       historia (Requisito 5.1, SUP-8). Solo informa.
   * </ul>
   */
  private String interpretar(RedirectAttributes flash, RegistroDeLibreEleccion resultado) {
    switch (resultado) {
      case RegistroDeLibreEleccion.Registrado registrado -> {
        flash.addFlashAttribute("registrado", true);
        ponerFeedbackEvaluacion(flash, registrado.evaluacion());
      }
      case RegistroDeLibreEleccion.Bloqueado bloqueado ->
          flash.addFlashAttribute(
              "bloqueo",
              "No se puede registrar la libre elección en curso del periodo "
                  + bloqueado.periodoEnCurso()
                  + ": existen créditos de libre elección en curso por actualizar de un periodo"
                  + " anterior. Resolverlos (pasarlos a aprobados o quitarlos) pertenece a otra"
                  + " historia de UC03.");
    }
    return REDIRECT;
  }

  /**
   * Pone en el flash el feedback de la evaluación de la acción recién ejecutada. El {@code switch}
   * es exhaustivo sobre {@link EvaluacionDeExigenciaVista}: si se agrega un caso, no compila hasta
   * mapearlo.
   */
  private void ponerFeedbackEvaluacion(
      RedirectAttributes flash, EvaluacionDeExigenciaVista evaluacion) {
    switch (evaluacion) {
      case EvaluacionDeExigenciaVista.Excedente excedente ->
          flash.addFlashAttribute("excedenteRegistrado", excedente.excedente().valor());
      case EvaluacionDeExigenciaVista.DentroDeLaExigencia dentro ->
          flash.addFlashAttribute("excedenteRegistrado", null);
      case EvaluacionDeExigenciaVista.ExigenciaNoDisponible noDisponible ->
          flash.addFlashAttribute("excedenteRegistrado", null);
    }
  }

  /**
   * Señala el campo inválido con su mensaje y conserva el valor que escribió el estudiante, sin
   * invocar al servicio (Requisitos 2.1, 2.2, 6.2). Redirige (PRG) al GET.
   */
  private String senalarCampo(
      RedirectAttributes flash, String campo, String valor, String mensaje) {
    flash.addFlashAttribute("campoInvalido", campo);
    flash.addFlashAttribute("mensajeInvalido", mensaje);
    flash.addFlashAttribute("valorInvalido", valor);
    return REDIRECT;
  }

  /**
   * Pone en el modelo del GET el estado de excedente derivado del avance guardado (Requisito 3.1).
   * El {@code switch} es exhaustivo sobre {@link EvaluacionDeExigenciaVista}.
   */
  private void ponerEvaluacion(ModelAndView vista, EvaluacionDeExigenciaVista evaluacion) {
    switch (evaluacion) {
      case EvaluacionDeExigenciaVista.Excedente excedente -> {
        vista.addObject("estadoExigencia", "EXCEDENTE");
        vista.addObject("excedente", excedente.excedente().valor());
      }
      case EvaluacionDeExigenciaVista.DentroDeLaExigencia dentro ->
          vista.addObject("estadoExigencia", "DENTRO");
      case EvaluacionDeExigenciaVista.ExigenciaNoDisponible noDisponible ->
          vista.addObject("estadoExigencia", "NO_DISPONIBLE");
    }
  }
}
