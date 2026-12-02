package co.edu.unal.rutaun.avance.dominio;

import co.edu.unal.rutaun.compartido.Creditos;
import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Raíz del agregado que guarda, para un estudiante, los créditos de libre elección aprobados y los
 * en curso (con el periodo del registro), asociados a su {@link EstudianteId}, a su {@link
 * ProgramaId} y, cuando existe, a la versión del consolidado vigente (Requisito 1).
 *
 * <p>Es inmutable: los métodos de cambio devuelven un nuevo agregado, no mutan el estado interno
 * (convención de agregados de RutaUN, igual que {@link
 * co.edu.unal.rutaun.normativa.dominio.Programa Programa}). Se crea con la fábrica {@link
 * #registrarVacio} y se reconstruye desde la base con {@link #reconstituir}, que no emite eventos.
 * Es un dominio puro: no conoce Spring, ni persistencia, ni fachadas; el periodo en curso y la
 * exigencia llegan como parámetros (los trae el servicio).
 */
public final class AvanceDeLibreEleccion {

  private final EstudianteId estudiante;
  private final ProgramaId programa;
  private final LibreEleccionAprobada aprobados;
  private final Optional<LibreEleccionEnCurso> enCurso;
  private final OptionalInt versionConsolidado;

  private AvanceDeLibreEleccion(
      EstudianteId estudiante,
      ProgramaId programa,
      LibreEleccionAprobada aprobados,
      Optional<LibreEleccionEnCurso> enCurso,
      OptionalInt versionConsolidado) {
    this.estudiante = ArgumentChecks.obligatorio(estudiante, "estudiante");
    this.programa = ArgumentChecks.obligatorio(programa, "programa");
    this.aprobados = ArgumentChecks.obligatorio(aprobados, "aprobados");
    this.enCurso = ArgumentChecks.obligatorio(enCurso, "enCurso");
    this.versionConsolidado = ArgumentChecks.obligatorio(versionConsolidado, "versionConsolidado");
  }

  /**
   * Registra el avance de un estudiante que aún no ha declarado nada: aprobados en 0, sin créditos
   * en curso y sin versión del consolidado (Requisito 1.4).
   *
   * @param estudiante dueño del avance; no null
   * @param programa programa del estudiante; no null
   * @return un avance vacío
   */
  public static AvanceDeLibreEleccion registrarVacio(EstudianteId estudiante, ProgramaId programa) {
    return new AvanceDeLibreEleccion(
        estudiante,
        programa,
        new LibreEleccionAprobada(new Creditos(0)),
        Optional.empty(),
        OptionalInt.empty());
  }

  /**
   * Reconstruye un avance ya guardado, con todos sus datos. No genera identidad nueva ni emite
   * eventos.
   *
   * @param estudiante dueño del avance; no null
   * @param programa programa del estudiante; no null
   * @param aprobados créditos aprobados; no null
   * @param enCurso créditos en curso con su periodo, si los hay; no null
   * @param versionConsolidado versión del consolidado contra la que se registró, si la hay; no null
   * @return el avance reconstruido
   */
  public static AvanceDeLibreEleccion reconstituir(
      EstudianteId estudiante,
      ProgramaId programa,
      LibreEleccionAprobada aprobados,
      Optional<LibreEleccionEnCurso> enCurso,
      OptionalInt versionConsolidado) {
    return new AvanceDeLibreEleccion(estudiante, programa, aprobados, enCurso, versionConsolidado);
  }

  /**
   * Devuelve un avance con los créditos aprobados <strong>reemplazados</strong> por estos
   * (Requisito 1.1). Reemplaza, no suma.
   *
   * @param creditos los créditos aprobados declarados; no null
   * @return un nuevo avance con los aprobados reemplazados
   */
  public AvanceDeLibreEleccion reemplazarAprobados(Creditos creditos) {
    ArgumentChecks.obligatorio(creditos, "creditos");
    return new AvanceDeLibreEleccion(
        estudiante, programa, new LibreEleccionAprobada(creditos), enCurso, versionConsolidado);
  }

  /**
   * Devuelve un avance con estos créditos <strong>sumados</strong> a los aprobados (Requisito 6.1):
   * modela la parte de libre elección de una materia reconocida fuera de la malla (S7, ext. 3e). Es
   * la única entrada que suma en vez de reemplazar.
   *
   * @param creditos los créditos de la materia fuera de la malla; no null
   * @return un nuevo avance con los aprobados sumados
   */
  public AvanceDeLibreEleccion sumarMateriaFueraDeLaMalla(Creditos creditos) {
    ArgumentChecks.obligatorio(creditos, "creditos");
    return new AvanceDeLibreEleccion(
        estudiante, programa, aprobados.suma(creditos), enCurso, versionConsolidado);
  }

  /**
   * Devuelve un avance con los créditos en curso <strong>reemplazados</strong> por estos, junto con
   * el periodo del registro (Requisito 1.2).
   *
   * @param creditos los créditos en curso declarados; no null
   * @param periodoEnCurso el periodo en que se registran; no null
   * @return un nuevo avance con los créditos en curso reemplazados
   */
  public AvanceDeLibreEleccion registrarEnCurso(
      Creditos creditos, PeriodoAcademico periodoEnCurso) {
    ArgumentChecks.obligatorio(creditos, "creditos");
    ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    return new AvanceDeLibreEleccion(
        estudiante,
        programa,
        aprobados,
        Optional.of(new LibreEleccionEnCurso(creditos, periodoEnCurso)),
        versionConsolidado);
  }

  /**
   * Indica si hay créditos en curso registrados en un periodo anterior al periodo en curso, es
   * decir, por actualizar (Requisito 5.1, S10).
   *
   * @param periodoEnCurso el periodo en curso contra el que se compara; no null
   * @return {@code true} si hay créditos en curso por actualizar
   */
  public boolean tienePorActualizar(PeriodoAcademico periodoEnCurso) {
    ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    return enCurso.map(curso -> curso.esPorActualizar(periodoEnCurso)).orElse(false);
  }

  /**
   * Devuelve los créditos que cuentan contra la exigencia: los aprobados más los en curso por
   * actualizar, que S10 cuenta como aprobados (Requisito 5.3).
   *
   * @param periodoEnCurso el periodo en curso contra el que se evalúa lo por actualizar; no null
   * @return los créditos que cuentan
   */
  public Creditos creditosQueCuentan(PeriodoAcademico periodoEnCurso) {
    ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    Creditos base = aprobados.creditos();
    return enCurso
        .filter(curso -> curso.esPorActualizar(periodoEnCurso))
        .map(curso -> base.suma(curso.creditos()))
        .orElse(base);
  }

  /**
   * Evalúa los créditos que cuentan contra la exigencia de libre elección (Requisito 3, 4).
   *
   * <ul>
   *   <li>exigencia ausente ⇒ {@link EvaluacionDeExigencia.ExigenciaNoDisponible}, sin inventar un
   *       valor por defecto (Requisito 4);
   *   <li>créditos que cuentan menores o iguales que la exigencia ⇒ {@link
   *       EvaluacionDeExigencia.DentroDeLaExigencia} (Requisito 3.4);
   *   <li>créditos que cuentan mayores que la exigencia ⇒ {@link EvaluacionDeExigencia.Excedente}
   *       con la diferencia (Requisito 3.1).
   * </ul>
   *
   * @param exigencia la exigencia de libre elección del consolidado vigente, si la hay; no null
   * @param periodoEnCurso el periodo en curso contra el que se evalúa lo por actualizar; no null
   * @return el resultado sellado de la evaluación
   */
  public EvaluacionDeExigencia evaluar(
      Optional<Creditos> exigencia, PeriodoAcademico periodoEnCurso) {
    ArgumentChecks.obligatorio(exigencia, "exigencia");
    ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    if (exigencia.isEmpty()) {
      return new EvaluacionDeExigencia.ExigenciaNoDisponible();
    }
    int cuentan = creditosQueCuentan(periodoEnCurso).valor();
    int exigidos = exigencia.get().valor();
    if (cuentan <= exigidos) {
      return new EvaluacionDeExigencia.DentroDeLaExigencia();
    }
    return new EvaluacionDeExigencia.Excedente(new Creditos(cuentan - exigidos));
  }

  /**
   * Devuelve un avance asociado a esta versión del consolidado vigente (Requisito 1.3).
   *
   * @param version la versión del consolidado contra la que se registró
   * @return un nuevo avance con la versión fijada
   */
  public AvanceDeLibreEleccion fijarVersionConsolidado(int version) {
    return new AvanceDeLibreEleccion(
        estudiante, programa, aprobados, enCurso, OptionalInt.of(version));
  }

  /**
   * Devuelve un avance sin versión del consolidado, para cuando no hay consolidado vigente
   * (Requisito 1.3, 4).
   *
   * @return un nuevo avance sin versión
   */
  public AvanceDeLibreEleccion sinVersionConsolidado() {
    return new AvanceDeLibreEleccion(estudiante, programa, aprobados, enCurso, OptionalInt.empty());
  }

  /** Dueño del avance. */
  public EstudianteId estudiante() {
    return estudiante;
  }

  /** Programa del estudiante. */
  public ProgramaId programa() {
    return programa;
  }

  /** Créditos de libre elección aprobados. */
  public LibreEleccionAprobada aprobados() {
    return aprobados;
  }

  /** Créditos de libre elección en curso con su periodo, si los hay. */
  public Optional<LibreEleccionEnCurso> enCurso() {
    return enCurso;
  }

  /** Versión del consolidado contra la que se registró, si la hay. */
  public OptionalInt versionConsolidado() {
    return versionConsolidado;
  }

  /**
   * No expone el conteo de créditos ni el {@link EstudianteId}, que son datos personales (Requisito
   * 7.2 / I5, Ley 1581 de 2012): no pueden filtrarse a logs ni a mensajes de diagnóstico.
   */
  @Override
  public String toString() {
    return "AvanceDeLibreEleccion";
  }
}
