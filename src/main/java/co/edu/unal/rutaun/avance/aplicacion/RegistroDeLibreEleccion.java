package co.edu.unal.rutaun.avance.aplicacion;

import co.edu.unal.rutaun.compartido.PeriodoAcademico;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;

/**
 * Resultado sellado de intentar registrar créditos de libre elección (UC03-HU03). El controlador
 * hace un {@code switch} exhaustivo sobre él; las extensiones del SRS se modelan como casos del
 * resultado, no como excepciones.
 */
public sealed interface RegistroDeLibreEleccion {

  /**
   * Se guardó el avance; trae la evaluación de la exigencia para la vista (excedente, dentro de la
   * exigencia o exigencia no disponible).
   *
   * @param evaluacion la evaluación de la exigencia tras guardar; no null
   */
  record Registrado(EvaluacionDeExigenciaVista evaluacion) implements RegistroDeLibreEleccion {

    /** Rechaza un valor nulo. */
    public Registrado {
      ArgumentChecks.obligatorio(evaluacion, "evaluacion");
    }
  }

  /**
   * UC03 ext. 2c / Requisito 5.1: hay créditos de libre elección en curso por actualizar de un
   * periodo anterior, así que no se registró el en curso del periodo en curso. Solo informa; la
   * resolución pertenece a otra historia (SUP-8).
   *
   * @param periodoEnCurso el periodo en curso contra el que se detectó el bloqueo; no null
   */
  record Bloqueado(PeriodoAcademico periodoEnCurso) implements RegistroDeLibreEleccion {

    /** Rechaza un valor nulo. */
    public Bloqueado {
      ArgumentChecks.obligatorio(periodoEnCurso, "periodoEnCurso");
    }
  }
}
