---
inclusion: always
---

   # RutaUN - Contexto del proyecto

Planeación de carrera UNAL. Ingeniería de Software I, Equipo Zeus.
Java 21 + Maven (usar siempre ./mvnw, nunca un Maven global). Paquete base: co.edu.unal.rutaun.

## Reglas obligatorias
- Antes de escribir código, leer AGENTS.md, CONTRIBUTING.md, README.md y docs/.
- Seguir las convenciones de CONTRIBUTING.md, .editorconfig y .gitmessage.
- Respetar el estilo y la arquitectura que ya existen en src/. No introducir
  librerías ni patrones nuevos sin avisarme.
- Si algo no existe en el código (entidades, servicios, registro de
  incidentes), NO inventarlo en silencio: decírmelo y proponer opciones.
- Trabajar en una rama a partir de develop.

## Pruebas
- Cada historia de usuario lleva: pruebas unitarias, una prueba web
  (capa de presentación/controlador) y una prueba de integración.
- Usar el framework de pruebas que ya esté en el pom.xml (hay rastros de jqwik:
  .jqwik-database). No agregar otro sin consultarme.
- Las pruebas deben pasar con: ./mvnw clean verify (JDK 21).

## Alcance actual
Caso de uso UC03 "Registrar avance en la malla", solo estas historias:
- UC03-HU03 (#15) Registrar créditos de libre elección
- UC03-HU01 (#13) Ver mi malla con el estado de cada materia
No implementar UC03-HU02 ni UC03-HU04.
   Learn about inclusion modes: https://kiro.dev/docs/steering/#inclusion-modes
