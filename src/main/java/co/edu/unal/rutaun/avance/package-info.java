/**
 * Avance: lo que el estudiante ha aprobado y cursa en libre eleccion, evaluado contra la exigencia
 * del programa. Depende de puertos porque su adaptador de identidad implementa la interfaz del
 * puerto que vive alla; no es ciclo, puertos no depende de avance.
 */
@ApplicationModule(
    displayName = "Avance",
    allowedDependencies = {"normativa", "periodoencurso", "compartido", "utilidades", "puertos"})
package co.edu.unal.rutaun.avance;

import org.springframework.modulith.ApplicationModule;
