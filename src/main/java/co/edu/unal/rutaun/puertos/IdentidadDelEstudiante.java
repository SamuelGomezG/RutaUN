package co.edu.unal.rutaun.puertos;

import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ProgramaId;

/**
 * Identidad del estudiante autenticado (SUP-2): entrega su {@link EstudianteId} y su {@link
 * ProgramaId}. Mientras no exista login ni sesión real, la aporta un adaptador provisional.
 */
public interface IdentidadDelEstudiante {

  /** El estudiante autenticado. */
  EstudianteId estudiante();

  /** El programa del estudiante autenticado. */
  ProgramaId programa();
}
