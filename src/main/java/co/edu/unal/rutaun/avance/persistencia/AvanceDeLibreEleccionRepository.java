package co.edu.unal.rutaun.avance.persistencia;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repositorio de Spring Data de {@link AvanceDeLibreEleccionEntity}. */
public interface AvanceDeLibreEleccionRepository
    extends JpaRepository<AvanceDeLibreEleccionEntity, UUID> {

  /**
   * Busca el avance de libre elección de un estudiante en un programa. La restricción {@code UNIQUE
   * (estudiante_id, programa_id)} garantiza, a lo sumo, una fila; quien guarda reutiliza su id para
   * actualizarla sin violar esa restricción.
   *
   * @param estudianteId identificador del estudiante dueño del avance
   * @param programaId identificador del programa del estudiante
   * @return el avance guardado, o vacío si el estudiante aún no registró créditos
   */
  Optional<AvanceDeLibreEleccionEntity> findByEstudianteIdAndProgramaId(
      UUID estudianteId, UUID programaId);
}
