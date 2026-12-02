# Requirements Document

## Introduction

Esta funcionalidad implementa la historia **UC03-HU03 (#15) · Registrar créditos de libre elección**: «Como estudiante, quiero registrar los créditos de libre elección que tengo aprobados y en curso, para que el sistema sepa cuánta libre elección me falta».

El alcance se acota, por decisión de quien desarrolla la historia (AGENTS.md, alcance del sprint 1), a un **módulo `avance` nuevo y mínimo** cuyo agregado guarda **únicamente** los créditos de libre elección (aprobados y en curso) del avance de un estudiante. El resto de UC03 (ver la malla completa, marcar materias, guardar el avance con control de concurrencia, plan vigente, sesión y login) queda **fuera de alcance** de esta funcionalidad.

Las normas académicas —cuántos créditos de libre elección exige el plan de estudios— son **datos que provienen del consolidado vigente** (módulo `normativa`), nunca constantes en el código (I6, I8). Nada de lo que RutaUN muestra es una inscripción ni una autorización; los avisos lo reflejan.

Toda la implementación, el vocabulario del dominio y la interfaz están en español, usando el glosario del SRS (`docs/requisitos/glosario/`).

Trazabilidad: UC03-HU03, extensiones UC03 4a, 4b, 2c y 3e, supuestos S7 y S10, garantía de éxito GE 4, invariante de privacidad I5 (Ley 1581 de 2012), e issue de GitHub #15.

## Supuestos y dependencias

Esta sección declara, de forma explícita, lo que esta funcionalidad **supone existente o depende de que exista**, por exigencia del alcance acotado.

- **SUP-1 · Módulo `avance` nuevo.** El módulo `avance` y su agregado de avance **no existen todavía**; esta funcionalidad los crea como un módulo mínimo que guarda solo los créditos de libre elección (aprobados y en curso) de un estudiante. No crea el avance completo de materias de UC03.
- **SUP-2 · Identidad del estudiante por un puerto/seam.** No existe aún login ni sesión real. El dueño del avance se identifica mediante un puerto (seam) de identidad proporcionado por la infraestructura, que entrega tanto el `EstudianteId` como el `ProgramaId` del estudiante. La identidad autenticada del estudiante y su programa se **suponen** entregados por ese mismo puerto; esta funcionalidad **no** construye autenticación (relación con I5; la precondición 1 de UC03 —«ha iniciado sesión»— se satisface por el seam).
- **SUP-3 · Sin `Estudiante`, sin sesión y sin `PlanDeCarrera`.** No existen todavía las entidades `Estudiante`, el manejo de sesión ni el agregado `PlanDeCarrera`. Esta funcionalidad no los crea ni depende de su comportamiento; en particular, no evalúa ni muestra efectos sobre un plan vigente (GM 5 de UC03 queda fuera de alcance).
- **SUP-4 · `MateriaReconocida` (S7) no existe.** La materia reconocida de S7 (nombre, código opcional, créditos, agrupación) **no existe todavía** como tipo del dominio. Para UC03 ext. 3e, esta funcionalidad modela únicamente la parte que corresponde a libre elección: sumar a la libre elección los créditos de una materia fuera de la malla que la Universidad contó como libre elección, sin crear el tipo `MateriaReconocida` ni el registro de materias reconocidas dentro de una agrupación.
- **SUP-5 · La exigencia de libre elección viene del consolidado.** La cantidad de créditos que exige el componente de libre elección se obtiene del consolidado vigente del programa a través de `co.edu.unal.rutaun.normativa.ConsultaNormativaFacade.exigenciaDeLibreEleccion(ProgramaId)`, que `avance` usa para obtener la exigencia del componente de libre elección (derivada del consolidado vigente). Nunca es una constante del código.
- **SUP-6 · El periodo en curso viene de su fachada.** El periodo en curso se obtiene de `co.edu.unal.rutaun.periodoencurso.PeriodoEnCursoFacade.actual()`.
- **SUP-7 · Bloques de construcción ya existentes.** Esta funcionalidad reutiliza, sin rediseñarlos: `co.edu.unal.rutaun.compartido.Creditos` (entero no negativo, con `suma()`), `co.edu.unal.rutaun.compartido.PeriodoAcademico` (semestre `AAAA-1`/`AAAA-2`, comparable) y `co.edu.unal.rutaun.compartido.ProgramaId`.
- **SUP-8 · La resolución de los créditos en curso por actualizar pertenece a otra historia.** La resolución de los Creditos_De_Libre_Eleccion_En_Curso_Por_Actualizar (pasarlos a aprobados o quitarlos) **no pertenece a esta historia**; la realiza otra historia de UC03 —concretamente **UC03-HU07 (#19)**— y queda **fuera de alcance** de esta funcionalidad. Mientras tanto, el mensaje de bloqueo de esta historia **solo informa** del bloqueo (que existen créditos de libre elección en curso por actualizar y que por eso no se puede registrar la libre elección en curso del periodo), sin ofrecer ni ejecutar la resolución. *(UC03 ext. 2c; UC03-HU07, #19)*

## Glossary

- **RutaUN**: el sistema que registra el avance del estudiante y lo compara con el consolidado vigente de su programa.
- **Avance_De_Libre_Eleccion**: el agregado nuevo del módulo `avance` que, para esta funcionalidad, guarda solo los créditos de libre elección aprobados y los créditos de libre elección en curso del avance de un estudiante, asociados a su `EstudianteId`, a su `ProgramaId` y a la versión del consolidado contra la que se registraron.
- **Estudiante**: dueño del avance, identificado por un `EstudianteId` y asociado a un `ProgramaId`, ambos entregados por el puerto de identidad (SUP-2); es el único que ve y modifica su avance (I5).
- **Creditos_De_Libre_Eleccion_Aprobados**: cantidad entera no negativa de créditos de libre elección que el estudiante declara aprobados.
- **Creditos_De_Libre_Eleccion_En_Curso**: cantidad entera no negativa de créditos de libre elección que el estudiante declara en curso en un solo periodo; cada registro guarda el periodo en curso en que se hizo (GE 4, GE/I6).
- **Creditos_De_Libre_Eleccion_En_Curso_Por_Actualizar**: la cantidad de créditos de libre elección en curso registrada en un periodo académico anterior al periodo en curso; S10 la cuenta como aprobada hasta que el estudiante la resuelva.
- **Exigencia_De_Libre_Eleccion**: la cantidad de créditos de libre elección que exige el componente de libre elección del plan de estudios, obtenida del consolidado vigente (SUP-5); es un dato de la norma.
- **Excedente_De_Libre_Eleccion**: la cantidad de créditos registrados (aprobados más en curso) que supera la Exigencia_De_Libre_Eleccion.
- **Periodo_En_Curso**: el periodo académico en curso, obtenido de `PeriodoEnCursoFacade.actual()` (SUP-6).
- **Validador_De_Creditos**: la parte de RutaUN que valida que un valor de créditos de libre elección sea un entero mayor o igual a 0.
- **Consolidado_Vigente**: la versión vigente del consolidado normativo del programa del estudiante, fuente de la Exigencia_De_Libre_Eleccion (SUP-5).

## Requirements

### Requisito 1 · Registrar créditos de libre elección aprobados y en curso

**Historia de usuario:** Como estudiante, quiero registrar los créditos de libre elección que tengo aprobados y en curso, para que RutaUN sepa cuánta libre elección me falta. *(UC03-HU03, #15; UC03 paso 3, GE 1)*

#### Criterios de aceptación

1. CUANDO el estudiante registra una cantidad de créditos de libre elección aprobados que es un entero mayor o igual a 0, EL RutaUN DEBERÁ guardar esa cantidad en el Avance_De_Libre_Eleccion del Estudiante, reemplazando el valor de créditos de libre elección aprobados que estuviera guardado antes (la única excepción que suma en lugar de reemplazar es la materia fuera de la malla del Requisito 6). *(UC03 paso 3, GE 1)*
2. CUANDO el estudiante registra una cantidad de créditos de libre elección en curso que es un entero mayor o igual a 0, EL RutaUN DEBERÁ guardar esa cantidad en el Avance_De_Libre_Eleccion del Estudiante, reemplazando el valor de créditos de libre elección en curso que estuviera guardado antes, junto con el Periodo_En_Curso obtenido de `PeriodoEnCursoFacade.actual()`. *(UC03 paso 3, GE 4, GE/I6)*
3. CUANDO exista un Consolidado_Vigente para el programa del Estudiante, EL RutaUN DEBERÁ asociar cada registro de créditos de libre elección al `EstudianteId` y al `ProgramaId` entregados por el puerto de identidad y a la versión de ese Consolidado_Vigente; CUANDO no exista un Consolidado_Vigente (el caso del Requisito 4), EL RutaUN DEBERÁ guardar el registro asociado solo al `EstudianteId` y al `ProgramaId`, sin versión de consolidado. *(GE 4, SUP-2, SUP-5, Requisito 4)*
4. DONDE el Estudiante aún no ha registrado créditos de libre elección, EL RutaUN DEBERÁ tratar los créditos de libre elección aprobados y en curso como 0. *(UC03 ext. 2a)*

### Requisito 2 · Validar que los créditos sean un entero mayor o igual a 0

**Historia de usuario:** Como estudiante, quiero que RutaUN rechace valores inválidos de créditos de libre elección sin perder el resto de lo que registré, para corregir solo el campo equivocado. *(UC03 ext. 4a)*

#### Criterios de aceptación

1. SI el valor de créditos de libre elección que el estudiante registra es negativo, decimal, vacío o no numérico, ENTONCES EL Validador_De_Creditos DEBERÁ señalar ese campo, indicar que se requiere un entero mayor o igual a 0 y conservar el resto del registro sin tomar ese valor. *(UC03 ext. 4a)*
2. SI el valor de créditos de libre elección es inválido, ENTONCES EL RutaUN DEBERÁ dejar el Avance_De_Libre_Eleccion guardado tal como estaba antes del intento. *(UC03 ext. 4a, GM 1)*
3. CUANDO el valor de créditos de libre elección es un entero mayor o igual a 0, EL Validador_De_Creditos DEBERÁ aceptarlo como válido. *(UC03 ext. 4a, bloque de construcción `Creditos`)*

### Requisito 3 · Avisar el excedente sobre lo que exige el componente

**Historia de usuario:** Como estudiante, quiero que RutaUN me avise cuando mis créditos de libre elección superan lo exigido, para entender que para el plan solo cuentan los exigidos. *(UC03 ext. 4b)*

#### Criterios de aceptación

1. CUANDO la suma de los créditos de libre elección aprobados y en curso supera la Exigencia_De_Libre_Eleccion del Consolidado_Vigente, EL RutaUN DEBERÁ mostrar el Excedente_De_Libre_Eleccion y avisar que para el plan solo se cuentan los créditos exigidos. *(UC03 ext. 4b)*
2. CUANDO la suma de los créditos de libre elección aprobados y en curso supera la Exigencia_De_Libre_Eleccion, EL RutaUN DEBERÁ guardar los créditos registrados tal como el estudiante los declaró. *(UC03 ext. 4b, GE 5)*
3. EL RutaUN DEBERÁ obtener la Exigencia_De_Libre_Eleccion del Consolidado_Vigente mediante `ConsultaNormativaFacade.consolidadoVigente(ProgramaId)` y la exigencia del componente de libre elección, y no de una constante del código. *(SUP-5, I6, I8)*
4. CUANDO la suma de los créditos de libre elección aprobados y en curso es menor o igual que la Exigencia_De_Libre_Eleccion, EL RutaUN DEBERÁ registrar los créditos sin mostrar un Excedente_De_Libre_Eleccion. *(UC03 ext. 4b)*

### Requisito 4 · Registrar créditos aunque no haya exigencia de libre elección disponible

**Historia de usuario:** Como estudiante, quiero que RutaUN guarde los créditos de libre elección que registro aunque todavía no se conozca cuántos exige mi programa, para no perder lo que declaré mientras no haya una exigencia que comparar. *(UC03 ext. 4b, GE)*

#### Criterios de aceptación

1. CUANDO no exista un Consolidado_Vigente para el programa del Estudiante, O el Consolidado_Vigente no tenga componente de libre elección, EL RutaUN DEBERÁ guardar de todas formas los créditos de libre elección registrados en el Avance_De_Libre_Eleccion. *(UC03 ext. 4b)*
2. CUANDO no exista un Consolidado_Vigente para el programa del Estudiante, O el Consolidado_Vigente no tenga componente de libre elección, EL RutaUN DEBERÁ abstenerse de calcular un Excedente_De_Libre_Eleccion. *(UC03 ext. 4b)*
3. CUANDO no exista un Consolidado_Vigente para el programa del Estudiante, O el Consolidado_Vigente no tenga componente de libre elección, EL RutaUN DEBERÁ tratar la Exigencia_De_Libre_Eleccion como no disponible, sin inventar, asumir ni fijar en el código un valor por defecto de Exigencia_De_Libre_Eleccion. *(UC03 ext. 4b, I6, I8)*

### Requisito 5 · Bloquear la libre elección en curso del periodo mientras haya una por actualizar

**Historia de usuario:** Como estudiante, quiero que RutaUN me impida registrar la libre elección en curso del periodo mientras tenga una por actualizar de un periodo anterior, para no acumular dos cantidades de un mismo concepto de un solo periodo. *(UC03 ext. 2c, S10)*

#### Criterios de aceptación

1. MIENTRAS el Avance_De_Libre_Eleccion tenga Creditos_De_Libre_Eleccion_En_Curso_Por_Actualizar (registrados en un periodo académico anterior al Periodo_En_Curso), EL RutaUN DEBERÁ impedir registrar créditos de libre elección en curso del Periodo_En_Curso y mostrar un mensaje que informe que existen créditos de libre elección en curso por actualizar (de un periodo anterior) y que por eso no se puede registrar la libre elección en curso del Periodo_En_Curso, remitiendo la resolución a otra historia (SUP-8). *(UC03 ext. 2c, SUP-8)*
2. MIENTRAS el Avance_De_Libre_Eleccion no tenga Creditos_De_Libre_Eleccion_En_Curso_Por_Actualizar, EL RutaUN DEBERÁ permitir registrar créditos de libre elección en curso del Periodo_En_Curso. *(UC03 ext. 2c)*
3. MIENTRAS existan Creditos_De_Libre_Eleccion_En_Curso_Por_Actualizar, EL RutaUN DEBERÁ contarlos como aprobados al calcular cuánta libre elección falta. *(S10)*

### Requisito 6 · Sumar los créditos de una materia fuera de la malla contada como libre elección

**Historia de usuario:** Como estudiante, quiero sumar a mi libre elección los créditos de una materia que cursé fuera de la malla y que la Universidad contó como libre elección, para que ese reconocimiento quede reflejado. *(UC03 ext. 3e, S7)*

#### Criterios de aceptación

1. CUANDO el estudiante indica que cursó una materia que no figura en la malla y que la Universidad contó como libre elección, con una cantidad de créditos que es un entero mayor o igual a 0, EL RutaUN DEBERÁ sumar esa cantidad a los créditos de libre elección aprobados del Avance_De_Libre_Eleccion. *(UC03 ext. 3e)*
2. SI la cantidad de créditos de la materia fuera de la malla es negativa, decimal, vacía o no numérica, ENTONCES EL Validador_De_Creditos DEBERÁ señalar ese campo, indicar que se requiere un entero mayor o igual a 0 y conservar el resto del registro. *(UC03 ext. 4a, 3e)*
3. CUANDO se suman los créditos de una materia fuera de la malla contada como libre elección, EL RutaUN DEBERÁ incluir esa cantidad en la suma que compara con la Exigencia_De_Libre_Eleccion para detectar el Excedente_De_Libre_Eleccion. *(UC03 ext. 3e, 4b)*

### Requisito 7 · Privacidad del avance

**Historia de usuario:** Como estudiante, quiero que mis créditos de libre elección sean privados, para que solo yo los vea y los modifique. *(I5, Ley 1581 de 2012)*

#### Criterios de aceptación

1. EL RutaUN DEBERÁ permitir ver y modificar el Avance_De_Libre_Eleccion únicamente al Estudiante dueño, identificado por su `EstudianteId`. *(I5, GM 6)*
2. EL RutaUN DEBERÁ excluir los créditos de libre elección del Estudiante de los registros de diagnóstico (logs). *(I5)*
3. EL RutaUN DEBERÁ usar datos ficticios, nunca datos personales reales, en las pruebas que registran créditos de libre elección. *(I5)*

### Requisito 8 · Pruebas verificables de la funcionalidad

**Historia de usuario:** Como integrante del Equipo Zeus, quiero que esta funcionalidad llegue con pruebas unitarias, una prueba web y una prueba de integración, para cumplir la definición de hecho del proyecto. *(AGENTS.md, CONTRIBUTING.md, docs/proceso/definicion-de-hecho.md)*

#### Criterios de aceptación

1. EL conjunto de pruebas DEBERÁ incluir pruebas unitarias que verifiquen la validación del entero de créditos de libre elección con los casos negativo, decimal, vacío y texto. *(Requisito 2; UC03 ext. 4a)*
2. EL conjunto de pruebas DEBERÁ incluir una prueba unitaria que verifique el cálculo del Excedente_De_Libre_Eleccion frente a la Exigencia_De_Libre_Eleccion. *(Requisito 3; UC03 ext. 4b)*
3. EL conjunto de pruebas DEBERÁ incluir una prueba unitaria que verifique el bloqueo del registro de la libre elección en curso del Periodo_En_Curso cuando existen Creditos_De_Libre_Eleccion_En_Curso_Por_Actualizar. *(Requisito 5; UC03 ext. 2c)*
4. EL conjunto de pruebas DEBERÁ incluir una prueba unitaria que verifique la suma de los créditos de una materia fuera de la malla contada como libre elección a los créditos aprobados. *(Requisito 6; UC03 ext. 3e)*
5. EL conjunto de pruebas DEBERÁ incluir una prueba unitaria que, cuando no exista un Consolidado_Vigente o este no tenga componente de libre elección, verifique que los créditos de libre elección se guardan, que NO se calcula un Excedente_De_Libre_Eleccion y que NO se asume ni se fija una Exigencia_De_Libre_Eleccion por defecto. *(Requisito 4; UC03 ext. 4b)*
6. EL conjunto de pruebas DEBERÁ incluir una prueba unitaria que verifique que registrar de nuevo los créditos de libre elección aprobados (o en curso) REEMPLAZA el valor anterior, en contraste con la materia fuera de la malla del Requisito 6, que SUMA. *(Requisito 1; Requisito 6)*
7. EL conjunto de pruebas DEBERÁ incluir una prueba de capa de presentación con MockMvc que verifique el comportamiento visible: el campo inválido señalado, el Excedente_De_Libre_Eleccion mostrado y el mensaje de bloqueo. *(Requisitos 2, 3, 5)*
8. EL conjunto de pruebas DEBERÁ incluir una prueba de integración, etiquetada con `@Tag("integracion")`, que recorra un flujo completo de registro de extremo a extremo con persistencia real de pruebas (H2 en memoria). *(GE 1, GE 4)*
9. EL conjunto de pruebas DEBERÁ ejecutarse y pasar con `./mvnw clean verify` sobre JDK 21 usando el framework de pruebas ya presente en `pom.xml`. *(rutaun-contexto.md, CONTRIBUTING.md)*
