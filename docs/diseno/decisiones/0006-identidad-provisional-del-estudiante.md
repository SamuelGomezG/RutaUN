---
title: "0006 · Identidad provisional del estudiante y módulo avance"
doc_type: "decisión"
estado: "propuesta"
fecha: "2026-12-09"
srs_ids:
  - UC03-HU03
  - S10
reemplaza: []
depends_on:
  - ../../requisitos/casos/UC03-registrar-avance-en-la-malla.md
  - ../../requisitos/glosario/04-avance.md
---

# 0006 · Identidad provisional del estudiante y módulo avance

## 0′ · Cuándo cargar este archivo

Antes de implementar o revisar UC03-HU03 (#15), de cambiar cómo se identifica al estudiante o de
ampliar el módulo `avance` con materias, plan o sesión. La fuente del comportamiento es UC03 y su
historia UC03-HU03.

Fecha: 2026-12-09 · Estado: **propuesta**

## Pregunta

¿Quién es el dueño de un avance mientras RutaUN no tiene cuentas ni sesión, y dónde vive el avance
mínimo que esta historia necesita?

## Respuesta

**UC03-HU03 crea un módulo `avance` mínimo** cuyo agregado `AvanceDeLibreEleccion` guarda solo los
créditos de libre elección aprobados y en curso de un estudiante, con su programa y la versión del
consolidado contra la que se registraron. No crea el avance completo de materias, el estudiante, el
plan ni la sesión.

**El dueño lo entrega el puerto `IdentidadDelEstudiante`** (`EstudianteId` y `ProgramaId`). Mientras
no exista login, un adaptador provisional activo solo en `dev` y `test` entrega un estudiante
sintético fijo y resuelve el programa de Ingeniería de Sistemas por su `codigoSia` contra
`ConsultaNormativaFacade`; nunca incrusta el UUID del programa. El adaptador vive en
`avance.aplicacion` y no en `puertos`, para no crear el ciclo `puertos → normativa → puertos`.

**La exigencia de libre elección es un dato de la norma**, no una constante: se obtiene de
`ConsultaNormativaFacade.exigenciaDeLibreEleccion(ProgramaId)`, que lee el componente de libre
elección de la versión vigente. El periodo en curso viene de `PeriodoEnCursoFacade.actual()`.

**Los créditos registrados que se comparan con la exigencia son los aprobados más los en curso**
(UC03 ext. 4b; S10 mantiene los de un periodo anterior como aprobados hasta que se resuelvan). Si
no hay consolidado vigente o no tiene componente de libre elección, el avance se guarda igual y no
se calcula un excedente ni se inventa una exigencia.

## Límites

- El adaptador provisional no es autenticación: la precondición «ha iniciado sesión» de UC03 se
  satisface por el seam mientras no exista la historia de cuentas. Reemplazarlo es trabajo de esa
  historia, no de UC03-HU03.
- La resolución de los créditos en curso por actualizar pertenece a UC03-HU07 (#19); esta historia
  solo bloquea el registro del periodo en curso y lo informa.
- La materia fuera de la malla se modela solo por sus créditos sumados a la libre elección; la
  `MateriaReconocida` de S7 y las materias de una agrupación quedan fuera de alcance.
- El avance guardado no se borra: cada registro reemplaza los créditos aprobados o en curso, y solo
  la materia fuera de la malla suma.

## Referencias

- UC03, extensiones 2c, 3e, 4a y 4b; UC03-HU03 (#15); S10.
- Glosario, «Avance», «En curso» y «Marca del avance».
- [`esquema-de-la-base.md`](../../datos/esquema-de-la-base.md), tabla `avance_libre_eleccion`.
