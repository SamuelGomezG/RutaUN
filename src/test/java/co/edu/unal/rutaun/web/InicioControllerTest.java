package co.edu.unal.rutaun.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.puertos.IdentidadDelEstudiante;
import co.edu.unal.rutaun.soporte.ConsultaNormativaFalsa;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InicioControllerTest {

  /** Estudiante sintetico fijo que entrega la identidad de prueba (Requisito 7.1). */
  private static final EstudianteId ESTUDIANTE =
      new EstudianteId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));

  /**
   * Doble {@code @Primary} de identidad: esta prueba de contexto completo no fija perfil, asi que
   * el adaptador provisional {@code IdentidadFijaDeDesarrollo} ({@code @Profile({"dev","test"})})
   * no se registra y {@code RegistroDeLibreEleccionService} se quedaria sin {@link
   * IdentidadDelEstudiante}. Se suple con un doble fijo (mismo patron que las pruebas web de {@code
   * normativa} y de {@code avance}); datos sinteticos (Requisito 7.3 / I5).
   */
  @TestConfiguration
  static class Dobles {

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
  }

  @Autowired private MockMvc mockMvc;

  @Test
  void tt01_inicioSirveLaPagina() throws Exception {
    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("RutaUN")));
  }

  @Test
  void uc06_paso1_inicioEnlazaALaConsultaDeNormativa() throws Exception {
    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("href=\"/programas\"")))
        .andExpect(content().string(containsString("Consultar regla del programa y su acuerdo")));
  }

  @Test
  void uc03_hu03_inicioEnlazaAlAvanceDeLibreEleccion() throws Exception {
    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("href=\"/estudiante/avance/libre-eleccion\"")))
        .andExpect(content().string(containsString("Registrar créditos de libre elección")));
  }
}
