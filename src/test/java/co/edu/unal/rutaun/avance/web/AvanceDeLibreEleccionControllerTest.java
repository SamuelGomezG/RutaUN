package co.edu.unal.rutaun.avance.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ParteDelAnio;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.periodoencurso.PeriodoEnCursoFacade;
import co.edu.unal.rutaun.puertos.IdentidadDelEstudiante;
import co.edu.unal.rutaun.soporte.ConsultaNormativaFalsa;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Prueba web de UC03-HU03 (#15) con MockMvc (Requisito 8.7): verifica el comportamiento visible del
 * formulario de libre elección. Sustituye la identidad por un {@code @Bean @Primary
 * IdentidadDelEstudiante} de prueba (patrón de las pruebas web de {@code normativa}) y pone dobles
 * {@code @Primary} para las fachadas de normativa y de periodo en curso; el servicio y el
 * repositorio H2 son los reales. Todos los datos son sintéticos (Requisito 7.3 / I5).
 *
 * <p>Las tres salidas visibles se ejercitan sobre Post/Redirect/Get: cada POST produce un redirect
 * y deja su mensaje en el flash; un GET que arrastra ese flash renderiza lo que ve el estudiante.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AvanceDeLibreEleccionControllerTest {

  private static final String RUTA = "/estudiante/avance/libre-eleccion";
  private static final String RUTA_APROBADOS = RUTA + "/aprobados";
  private static final String RUTA_EN_CURSO = RUTA + "/en-curso";

  /** Estudiante y programa sintéticos fijos que entrega la identidad de prueba (Requisito 7.1). */
  private static final EstudianteId ESTUDIANTE =
      new EstudianteId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));

  /** Exigencia de libre elección del consolidado de prueba: 10 créditos (Requisito 3.3). */
  private static final Creditos EXIGENCIA = new Creditos(10);

  private static final PeriodoAcademico PERIODO_INICIAL =
      new PeriodoAcademico(2026, ParteDelAnio.PRIMERO);
  private static final PeriodoAcademico PERIODO_SIGUIENTE =
      new PeriodoAcademico(2026, ParteDelAnio.SEGUNDO);

  /**
   * Periodo en curso mutable del doble de la fachada: arranca en {@link #PERIODO_INICIAL} y la
   * prueba lo avanza a {@link #PERIODO_SIGUIENTE} para provocar el bloqueo del en curso por
   * actualizar (Requisito 5.1).
   */
  private static final AtomicReference<PeriodoAcademico> PERIODO_EN_CURSO =
      new AtomicReference<>(PERIODO_INICIAL);

  /**
   * Dobles {@code @Primary} de identidad y fachadas: ganan sobre el adaptador provisional y los
   * servicios reales (patrón de las pruebas web de {@code normativa}).
   */
  @TestConfiguration
  static class Dobles {

    /** Identidad fija de prueba: entrega el estudiante y el programa sintéticos (Requisito 7.1). */
    @Bean
    @Primary
    IdentidadDelEstudiante identidad() {
      return new IdentidadDelEstudiante() {
        @Override
        public EstudianteId estudiante() {
          return ESTUDIANTE;
        }

        @Override
        public ProgramaId programa() {
          return ConsultaNormativaFalsa.SISTEMAS;
        }
      };
    }

    /** Normativa falsa con una exigencia de libre elección presente (Requisito 3.3). */
    @Bean
    @Primary
    ConsultaNormativaFacade consultaNormativa() {
      return ConsultaNormativaFalsa.conReglas().conExigenciaDeLibreEleccion(EXIGENCIA);
    }

    /** Periodo en curso tomado del contador mutable de la prueba. */
    @Bean
    @Primary
    PeriodoEnCursoFacade periodoEnCurso() {
      return PERIODO_EN_CURSO::get;
    }
  }

  @Autowired private MockMvc mockMvc;

  @Test
  void uc03_hu03_formularioSenalaInvalidoMuestraExcedenteYBloqueo() throws Exception {
    PERIODO_EN_CURSO.set(PERIODO_INICIAL);

    // (0) El GET muestra los créditos actuales (0 si no hay, Requisito 1.4) y cuánto falta para
    // la exigencia de 10 (Requisito 3.1, UC03 ext. 4b).
    mockMvc
        .perform(get(RUTA))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("name=\"creditosAprobados\"")))
        .andExpect(content().string(containsString("value=\"0\"")))
        .andExpect(content().string(containsString("Te faltan 10 créditos")));

    // (1) Campo inválido señalado (Requisito 2.1): un texto no numérico no invoca al servicio;
    // el POST redirige (PRG) con el campo y el mensaje en el flash, y el GET que arrastra el flash
    // los muestra, conservando el valor escrito.
    Map<String, Object> flashInvalido =
        flashDe(
            mockMvc
                .perform(post(RUTA_APROBADOS).param("creditosAprobados", "abc"))
                .andExpect(status().is3xxRedirection())
                .andReturn());
    mockMvc
        .perform(get(RUTA).flashAttrs(flashInvalido))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("El campo creditosAprobados")))
        .andExpect(content().string(containsString("se requiere un entero mayor o igual a 0")));

    // (2) Excedente mostrado (Requisito 3.1): registrar 15 aprobados (reemplaza) supera la
    // exigencia de 10; el GET deriva el excedente del avance guardado y muestra la etiqueta
    // "Excedente_De_Libre_Eleccion" con la diferencia (15 - 10 = 5).
    mockMvc
        .perform(post(RUTA_APROBADOS).param("creditosAprobados", "15"))
        .andExpect(status().is3xxRedirection());
    mockMvc
        .perform(get(RUTA))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("value=\"15\"")))
        .andExpect(content().string(containsString("Excedente de libre elección:")))
        .andExpect(content().string(containsString(">5<")));

    // (3) Bloqueo mostrado (Requisito 5.1): registrar en curso en el periodo inicial y luego
    // avanzar el periodo en curso deja ese en curso "por actualizar"; un nuevo POST de en curso
    // devuelve Bloqueado (no guarda) y deja el mensaje en el flash, que el GET muestra.
    mockMvc
        .perform(post(RUTA_EN_CURSO).param("creditosEnCurso", "4"))
        .andExpect(status().is3xxRedirection());
    mockMvc
        .perform(get(RUTA))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("value=\"4\"")))
        .andExpect(
            content()
                .string(
                    containsString(
                        "Créditos en curso registrados en el periodo " + PERIODO_INICIAL)));
    PERIODO_EN_CURSO.set(PERIODO_SIGUIENTE);
    Map<String, Object> flashBloqueo =
        flashDe(
            mockMvc
                .perform(post(RUTA_EN_CURSO).param("creditosEnCurso", "3"))
                .andExpect(status().is3xxRedirection())
                .andReturn());
    mockMvc
        .perform(get(RUTA).flashAttrs(flashBloqueo))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .string(
                    containsString("No se puede registrar la libre elección en curso del periodo")))
        .andExpect(content().string(containsString("por actualizar")));
  }

  /**
   * Extrae el flash de un POST para arrastrarlo al GET siguiente, como haría el navegador (PRG).
   */
  private static Map<String, Object> flashDe(MvcResult resultado) {
    return resultado.getFlashMap();
  }
}
