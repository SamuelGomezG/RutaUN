package co.edu.unal.rutaun.avance.aplicacion;

import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.normativa.ProgramaVista;
import co.edu.unal.rutaun.puertos.IdentidadDelEstudiante;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * PROVISIONAL (SUP-2, SUP-3): entrega una identidad fija de desarrollo mientras no existan login ni
 * sesión. Solo activa en los perfiles {@code dev} y {@code test}; nunca en producción. Se reemplaza
 * por el adaptador real de la sesión.
 *
 * <p>No incrusta el UUID del programa (que depende de la semilla): resuelve el {@link ProgramaId}
 * por el {@code codigoSia} de Ingeniería de Sistemas contra {@link ConsultaNormativaFacade}. Vive
 * en el módulo {@code avance} (no en {@code puertos}) para evitar un ciclo {@code puertos ->
 * normativa -> puertos}: {@code avance} ya depende de {@code normativa} y {@code puertos} no
 * depende de {@code avance}.
 */
@Component
@Profile({"dev", "test"})
final class IdentidadFijaDeDesarrollo implements IdentidadDelEstudiante {

  /** Código SIA del programa de Ingeniería de Sistemas sembrado (nunca un UUID incrustado). */
  private static final String CODIGO_SIA_SISTEMAS = "2879";

  /** Estudiante de desarrollo: UUID sembrado fijo (no existe en la normativa; es aceptable). */
  private static final EstudianteId ESTUDIANTE =
      new EstudianteId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));

  private final ConsultaNormativaFacade normativa;

  IdentidadFijaDeDesarrollo(ConsultaNormativaFacade normativa) {
    this.normativa = ArgumentChecks.obligatorio(normativa, "normativa");
  }

  @Override
  public EstudianteId estudiante() {
    return ESTUDIANTE;
  }

  @Override
  public ProgramaId programa() {
    return normativa.programas().stream()
        .filter(p -> CODIGO_SIA_SISTEMAS.equals(p.codigoSia()))
        .map(ProgramaVista::id)
        .findFirst()
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "No hay programa sembrado con codigo SIA " + CODIGO_SIA_SISTEMAS));
  }
}
