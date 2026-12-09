package co.edu.unal.rutaun.normativa.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.ClasificacionRegla;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.normativa.TipoComponente;
import co.edu.unal.rutaun.normativa.dominio.Componente;
import co.edu.unal.rutaun.normativa.dominio.ComponenteDeLibreEleccion;
import co.edu.unal.rutaun.normativa.dominio.DatosDeRegla;
import co.edu.unal.rutaun.normativa.dominio.ExigenciaCreditos;
import co.edu.unal.rutaun.normativa.dominio.Fuente;
import co.edu.unal.rutaun.normativa.dominio.Norma;
import co.edu.unal.rutaun.normativa.dominio.Regla;
import co.edu.unal.rutaun.normativa.persistencia.NormaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaEntity;
import co.edu.unal.rutaun.normativa.persistencia.ProgramaRepository;
import co.edu.unal.rutaun.normativa.persistencia.ReglaEnVersionEntity;
import co.edu.unal.rutaun.normativa.persistencia.VersionDelConsolidadoRepository;
import co.edu.unal.rutaun.normativa.persistencia.VersionEntity;
import co.edu.unal.rutaun.soporte.PruebaDeIntegracion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC03-HU03 (#15): la fachada de Normativa expone la exigencia del componente de libre elección del
 * consolidado vigente (SUP-5, Requisito 3.3). {@code avance} la obtiene de aquí, nunca de una
 * constante del código (I6, I8).
 *
 * <p>Ejercita el camino real de {@link ConsultaNormativaService#exigenciaDeLibreEleccion}: lee la
 * versión vigente, sus reglas mostradas y reconoce el {@link ComponenteDeLibreEleccion} para
 * devolver {@code exigencia().exigidos()}. Guarda la norma con sus reglas y la versión con sus
 * filas, como el agregado de #143. Usa datos sintéticos (Requisito 7.3 / I5): ningún dato personal
 * real.
 *
 * <p>Lleva {@code @Transactional}: lo que guarda se deshace al terminar y no queda en la base que
 * comparten las demás pruebas.
 */
@PruebaDeIntegracion
@Transactional
class ConsultaNormativaServiceExigenciaDeLibreEleccionTest {

  @Autowired private ConsultaNormativaFacade consulta;
  @Autowired private ProgramaRepository programas;
  @Autowired private VersionDelConsolidadoRepository versiones;
  @Autowired private NormaRepository normas;
  @PersistenceContext private EntityManager entityManager;

  @Test
  void uc03_req33_exigenciaConComponenteDevuelveCreditos() {
    ProgramaId programa =
        programaConUnaVersionYReglas(
            new DatosDeRegla.DeComponente(
                new ComponenteDeLibreEleccion(
                    "Libre elección", ExigenciaCreditos.de(new Creditos(32)), List.of())));

    assertThat(consulta.exigenciaDeLibreEleccion(programa)).contains(new Creditos(32));
  }

  @Test
  void uc03_req33_exigenciaSinComponenteDevuelveVacio() {
    ProgramaId programa =
        programaConUnaVersionYReglas(
            new DatosDeRegla.DeComponente(
                new Componente(
                    "Fundamentación",
                    TipoComponente.FUNDAMENTACION,
                    ExigenciaCreditos.de(new Creditos(40)),
                    List.of(),
                    List.of())),
            new DatosDeRegla.DePrograma(new Creditos(160)));

    assertThat(consulta.exigenciaDeLibreEleccion(programa)).isEmpty();
  }

  @Test
  void uc03_req33_exigenciaSinConsolidadoDevuelveVacio() {
    UUID programaId = UUID.randomUUID();
    programas.save(
        new ProgramaEntity(
            programaId,
            "Programa sin consolidado",
            "T-EX-" + programaId.toString().substring(0, 8),
            "Ingeniería",
            "ING"));
    entityManager.flush();

    assertThat(consulta.exigenciaDeLibreEleccion(new ProgramaId(programaId))).isEmpty();
  }

  /**
   * Crea un programa con su versión vigente y una regla vigente por cada dato dado, todas de una
   * norma sintética nueva. Devuelve el {@link ProgramaId} del programa.
   */
  private ProgramaId programaConUnaVersionYReglas(DatosDeRegla... datos) {
    UUID programaId = UUID.randomUUID();
    programas.save(
        new ProgramaEntity(
            programaId,
            "Programa de prueba " + programaId.toString().substring(0, 8),
            "T-EX-" + programaId.toString().substring(0, 8),
            "Ingeniería",
            "ING"));
    entityManager.flush();

    Norma norma = ReglasDePrueba.normaNueva();
    List<Regla> reglas = new ArrayList<>();
    for (DatosDeRegla dato : datos) {
      reglas.add(
          Regla.registrar(
              "Objeto de prueba",
              "Enunciado de prueba",
              new Fuente(norma.id(), "art. 1"),
              Optional.empty(),
              ClasificacionRegla.DEL_PLAN,
              Optional.empty(),
              dato));
    }
    normas.save(NormaMapper.aEntidad(norma, reglas));
    entityManager.flush();

    // La versión referencia las reglas ya guardadas: su clave foránea apunta a regla.
    versiones.save(
        new VersionEntity(
            UUID.randomUUID(),
            programaId,
            1,
            LocalDate.of(2026, 1, 1),
            "PRUEBA",
            null,
            null,
            1,
            null,
            null,
            reglas.stream()
                .map(
                    regla ->
                        new ReglaEnVersionEntity(UUID.randomUUID(), regla.id().valor(), "VIGENTE"))
                .toList()));
    entityManager.flush();
    entityManager.clear();
    return new ProgramaId(programaId);
  }
}
