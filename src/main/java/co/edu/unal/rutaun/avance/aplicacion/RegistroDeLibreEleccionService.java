package co.edu.unal.rutaun.avance.aplicacion;

import co.edu.unal.rutaun.avance.dominio.AvanceDeLibreEleccion;
import co.edu.unal.rutaun.avance.dominio.EvaluacionDeExigencia;
import co.edu.unal.rutaun.avance.dominio.LibreEleccionAprobada;
import co.edu.unal.rutaun.avance.dominio.LibreEleccionEnCurso;
import co.edu.unal.rutaun.avance.persistencia.AvanceDeLibreEleccionEntity;
import co.edu.unal.rutaun.avance.persistencia.AvanceDeLibreEleccionRepository;
import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.periodoencurso.PeriodoEnCursoFacade;
import co.edu.unal.rutaun.puertos.IdentidadDelEstudiante;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orquestador de UC03-HU03 (#15): registra los créditos de libre elección aprobados y en curso del
 * estudiante, los guarda y evalúa su excedente frente a la exigencia del consolidado vigente.
 *
 * <p>El dueño del avance lo determina el {@link IdentidadDelEstudiante} (su {@link EstudianteId} y
 * su {@link ProgramaId}), nunca la URL ni el formulario (Requisito 7.1). La exigencia de libre
 * elección y la versión del consolidado vienen de {@link ConsultaNormativaFacade}; el periodo en
 * curso, de {@link PeriodoEnCursoFacade}. Las fachadas, el repositorio y el puerto los usa solo
 * esta capa de aplicación (CapasTest).
 *
 * <p>Las extensiones del SRS se devuelven como resultados sellados ({@link
 * RegistroDeLibreEleccion}, {@link EvaluacionDeExigenciaVista}), no como excepciones. La validación
 * del entero de créditos ocurre antes de llegar aquí (en la capa web): un valor inválido no
 * construye {@link Creditos} y el servicio no se invoca, de modo que el avance guardado queda
 * intacto (Requisito 2.1, 2.2).
 */
@Service
public class RegistroDeLibreEleccionService {

  private final IdentidadDelEstudiante identidad;
  private final ConsultaNormativaFacade normativa;
  private final PeriodoEnCursoFacade periodoEnCurso;
  private final AvanceDeLibreEleccionRepository avances;

  /** Crea el servicio con sus dependencias; todas obligatorias. */
  public RegistroDeLibreEleccionService(
      IdentidadDelEstudiante identidad,
      ConsultaNormativaFacade normativa,
      PeriodoEnCursoFacade periodoEnCurso,
      AvanceDeLibreEleccionRepository avances) {
    this.identidad = ArgumentChecks.obligatorio(identidad, "identidad");
    this.normativa = ArgumentChecks.obligatorio(normativa, "normativa");
    this.periodoEnCurso = ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    this.avances = ArgumentChecks.obligatorio(avances, "avances");
  }

  /**
   * Registra (reemplaza) los créditos de libre elección aprobados del estudiante, guarda el avance
   * y devuelve la evaluación de la exigencia (Requisito 1.1).
   *
   * @param creditos los créditos aprobados declarados; no null
   * @return el resultado con la evaluación tras guardar
   */
  @Transactional
  public RegistroDeLibreEleccion registrarAprobados(Creditos creditos) {
    ArgumentChecks.obligatorio(creditos, "creditos");
    AvanceDeLibreEleccion avance = cargarOCrear();
    return guardarYEvaluar(avance.reemplazarAprobados(creditos));
  }

  /**
   * Registra (reemplaza) los créditos de libre elección en curso del periodo en curso (Requisito
   * 1.2, 5). Si el avance tiene créditos en curso por actualizar de un periodo anterior, no guarda
   * y devuelve {@link RegistroDeLibreEleccion.Bloqueado} (Requisito 5.1); si no, registra y evalúa
   * (Requisito 5.2).
   *
   * @param creditos los créditos en curso declarados; no null
   * @return {@code Bloqueado} si hay por actualizar; si no, {@code Registrado} con la evaluación
   */
  @Transactional
  public RegistroDeLibreEleccion registrarEnCurso(Creditos creditos) {
    ArgumentChecks.obligatorio(creditos, "creditos");
    PeriodoAcademico actual = periodoEnCurso.actual();
    AvanceDeLibreEleccion avance = cargarOCrear();
    if (avance.tienePorActualizar(actual)) {
      return new RegistroDeLibreEleccion.Bloqueado(actual);
    }
    return guardarYEvaluar(avance.registrarEnCurso(creditos, actual));
  }

  /**
   * Suma los créditos de una materia cursada fuera de la malla y contada como libre elección a los
   * aprobados (Requisito 6.1), guarda el avance y evalúa (Requisito 6.3: la suma entra en el
   * cálculo del excedente). Es la única entrada que suma en vez de reemplazar.
   *
   * @param creditos los créditos de la materia fuera de la malla; no null
   * @return el resultado con la evaluación tras guardar
   */
  @Transactional
  public RegistroDeLibreEleccion sumarMateriaFueraDeLaMalla(Creditos creditos) {
    ArgumentChecks.obligatorio(creditos, "creditos");
    AvanceDeLibreEleccion avance = cargarOCrear();
    return guardarYEvaluar(avance.sumarMateriaFueraDeLaMalla(creditos));
  }

  /**
   * Consulta de solo lectura para el GET: carga el avance guardado del estudiante (o lo trata como
   * 0 si aún no registró nada, Requisito 1.4), resuelve la exigencia y devuelve los créditos
   * guardados, cuántos faltan y la evaluación actual del excedente, derivados del avance guardado
   * (Requisito 3.1). No guarda nada.
   *
   * @return la vista del avance guardado y su evaluación
   */
  @Transactional(readOnly = true)
  public LibreEleccionVista consultar() {
    AvanceDeLibreEleccion avance = cargarOCrear();
    Optional<Creditos> exigencia = normativa.exigenciaDeLibreEleccion(avance.programa());
    Optional<Creditos> faltan =
        exigencia.map(
            creditos ->
                new Creditos(Math.max(creditos.valor() - avance.creditosRegistrados().valor(), 0)));
    return new LibreEleccionVista(
        avance.aprobados().creditos(),
        avance.enCurso().map(LibreEleccionEnCurso::creditos),
        avance.enCurso().map(LibreEleccionEnCurso::periodo),
        faltan,
        aVista(avance.evaluar(exigencia)));
  }

  /**
   * Carga el avance del estudiante por {@code (estudiante, programa)} o, si aún no existe, crea uno
   * vacío (Requisito 1.4). El dueño lo entrega el puerto de identidad (Requisito 7.1).
   */
  private AvanceDeLibreEleccion cargarOCrear() {
    EstudianteId estudiante = identidad.estudiante();
    ProgramaId programa = identidad.programa();
    return avances
        .findByEstudianteIdAndProgramaId(estudiante.valor(), programa.valor())
        .map(RegistroDeLibreEleccionService::aDominio)
        .orElseGet(() -> AvanceDeLibreEleccion.registrarVacio(estudiante, programa));
  }

  /**
   * Resuelve la versión del consolidado, guarda el avance (reutilizando el id de la fila existente
   * o creando uno nuevo) y devuelve la evaluación de la exigencia.
   *
   * <p>Si hay consolidado vigente, asocia su versión (Requisito 1.3); si no, guarda igual sin
   * versión (Requisito 1.3, 4). La evaluación usa la exigencia de libre elección: ausente ⇒ {@link
   * EvaluacionDeExigencia.ExigenciaNoDisponible} (Requisito 4), sin inventar un valor por defecto.
   */
  private RegistroDeLibreEleccion guardarYEvaluar(AvanceDeLibreEleccion avance) {
    AvanceDeLibreEleccion conVersion = conVersionDelConsolidado(avance);
    guardar(conVersion);
    return new RegistroDeLibreEleccion.Registrado(aVista(evaluar(conVersion)));
  }

  /**
   * Asocia la versión del consolidado vigente si existe (Requisito 1.3); si no hay consolidado
   * vigente, deja el avance sin versión (Requisito 1.3, 4).
   */
  private AvanceDeLibreEleccion conVersionDelConsolidado(AvanceDeLibreEleccion avance) {
    return normativa
        .consolidadoVigente(avance.programa())
        .map(consolidado -> avance.fijarVersionConsolidado(consolidado.version()))
        .orElseGet(avance::sinVersionConsolidado);
  }

  /** Evalúa el excedente del avance contra la exigencia del consolidado. */
  private EvaluacionDeExigencia evaluar(AvanceDeLibreEleccion avance) {
    Optional<Creditos> exigencia = normativa.exigenciaDeLibreEleccion(avance.programa());
    return avance.evaluar(exigencia);
  }

  /**
   * Guarda el avance con el patrón cargar-o-crear: si ya existe una fila para el par {@code
   * (estudiante, programa)}, reutiliza su id y la actualiza (merge); si no, inserta una fila nueva
   * con un id nuevo. Reutilizar el id al actualizar evita chocar con la restricción {@code UNIQUE
   * (estudiante_id, programa_id)} y crear una fila duplicada.
   */
  private void guardar(AvanceDeLibreEleccion avance) {
    UUID estudianteId = avance.estudiante().valor();
    UUID programaId = avance.programa().valor();
    Optional<AvanceDeLibreEleccionEntity> existente =
        avances.findByEstudianteIdAndProgramaId(estudianteId, programaId);
    AvanceDeLibreEleccionEntity entidad =
        existente.orElseGet(
            () ->
                new AvanceDeLibreEleccionEntity(
                    UUID.randomUUID(), estudianteId, programaId, 0, null, null, null));
    entidad.setCreditosAprobados(avance.aprobados().creditos().valor());
    Optional<LibreEleccionEnCurso> enCurso = avance.enCurso();
    entidad.setCreditosEnCurso(
        enCurso.map(curso -> curso.creditos().valor()).orElse(null),
        enCurso.map(curso -> curso.periodo().toString()).orElse(null));
    OptionalInt version = avance.versionConsolidado();
    entidad.setVersionConsolidado(version.isPresent() ? version.getAsInt() : null);
    avances.save(entidad);
  }

  /** Reconstruye el agregado del dominio desde su fila, sin emitir eventos. */
  private static AvanceDeLibreEleccion aDominio(AvanceDeLibreEleccionEntity entidad) {
    Optional<LibreEleccionEnCurso> enCurso =
        entidad.getCreditosEnCurso() == null
            ? Optional.empty()
            : Optional.of(
                new LibreEleccionEnCurso(
                    new Creditos(entidad.getCreditosEnCurso()),
                    PeriodoAcademico.desdeTexto(entidad.getPeriodoEnCurso())));
    OptionalInt version =
        entidad.getVersionConsolidado() == null
            ? OptionalInt.empty()
            : OptionalInt.of(entidad.getVersionConsolidado());
    return AvanceDeLibreEleccion.reconstituir(
        new EstudianteId(entidad.getEstudianteId()),
        new ProgramaId(entidad.getProgramaId()),
        new LibreEleccionAprobada(new Creditos(entidad.getCreditosAprobados())),
        enCurso,
        version);
  }

  /**
   * Traduce el resultado del dominio a la vista de presentación. El {@code switch} es exhaustivo:
   * si se agrega un caso al dominio, no compila hasta mapearlo.
   */
  private static EvaluacionDeExigenciaVista aVista(EvaluacionDeExigencia evaluacion) {
    return switch (evaluacion) {
      case EvaluacionDeExigencia.Excedente e ->
          new EvaluacionDeExigenciaVista.Excedente(e.excedente());
      case EvaluacionDeExigencia.DentroDeLaExigencia e ->
          new EvaluacionDeExigenciaVista.DentroDeLaExigencia();
      case EvaluacionDeExigencia.ExigenciaNoDisponible e ->
          new EvaluacionDeExigenciaVista.ExigenciaNoDisponible();
    };
  }
}
