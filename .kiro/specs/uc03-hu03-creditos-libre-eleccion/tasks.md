# Implementation Plan: UC03-HU03 · Registrar créditos de libre elección

## Overview

Plan de implementación incremental y dirigido por pruebas para el módulo `avance` nuevo y mínimo
(SUP-1), derivado de `requirements.md` (aprobado) y `design.md` (aprobado). El lenguaje es **Java 21**
(el diseño usa Java concreto, no pseudocódigo), con el framework de pruebas ya presente en `pom.xml`
(JUnit + AssertJ + Mockito + MockMvc + H2), respetando Spring Modulith, ArchUnit (`ModulosTest`,
`CapasTest`, `NombresTest`, `EntidadesTest`), Checkstyle/Spotless (Google Java Style) y la convención
de nombres de prueba del SRS (minúscula inicial, separadores `_`, id del SRS en el nombre, datos
sintéticos — Requisito 7.3 / I5).

Como el diseño **omite la sección Correctness Properties** a propósito (es validación de entero,
CRUD de reemplazo/suma y un cálculo simple de excedente/bloqueo, Testing Strategy › Property-Based
Testing), este plan **no** incluye pruebas basadas en propiedades: solo pruebas por ejemplo
(unitarias), una prueba web con MockMvc y una de integración, que es lo que exige el Requisito 8.

### Preparación del entorno (antes de cualquier `./mvnw`)

El proyecto exige JDK 21 (Requisito 8.9). Como cada comando `execute` corre en una **shell nueva**,
las variables de entorno **no persisten** entre comandos: hay que **re-aplicar** el JDK 21 antes de
**cada** invocación de `./mvnw` (`./mvnw clean verify`, `./mvnw test -Dtest=...`,
`./mvnw spotless:apply`, etc.). En PowerShell, antes de cada `./mvnw`, ejecutar y verificar:

```
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version   # debe decir 21
```

Cada tarea que ejecuta `./mvnw` incluye un recordatorio corto («Recordatorio: fijar JDK 21 (ver
Overview) antes de `./mvnw`.») en vez de repetir el bloque completo.

Orden lógico: (1) build de referencia; (2) `EstudianteId` en `compartido`; (3) el grupo de commit de
`normativa` (método de la fachada → implementación en el servicio → actualización de dobles → nueva
prueba unitaria de la exigencia → ejecución de las pruebas de `normativa` para cerrar el grupo);
(4) puerto de identidad + adaptador provisional **en `avance`** (ubicación ya decidida) y la
verificación de módulos con `ModulosTest` inmediatamente después; (5) `package-info` del módulo
`avance` **antes del dominio** y una segunda verificación de módulos con `ModulosTest`; (6) dominio de
`avance` (value objects → agregado → pruebas); (7) persistencia y migraciones Flyway; (8) servicio de
aplicación y sus pruebas; (9) `ParseoDeCreditos` y su prueba, web + plantilla, y la prueba web con
MockMvc; (10) prueba de integración; (11) verificación final + inventario de cambios por módulo.

Convenciones transversales que cada tarea respeta cuando aplica:
- Toda tarea que crea o modifica código Java **termina ejecutando `./mvnw spotless:apply`** como
  último sub-paso (condición 5). Las tareas que solo ejecutan un comando (build de referencia, las
  dos corridas de `ModulosTest`, la ejecución de pruebas de `normativa`, la verificación final) no lo
  necesitan.
- **Ninguna tarea es opcional**: todas las pruebas son obligatorias (condición 4); no se usa el
  marcador `*`.
- Antes de **cada** `./mvnw` se fija JDK 21 (ver «Preparación del entorno»); el entorno no persiste
  entre comandos.
- Todos los identificadores son ASCII (sin tildes ni eñes), por `NombresTest`.

## Tasks

- [x] 1. Establecer el build de referencia (baseline) sin cambios
  - Verificar primero que `java -version` reporta **21** (ver «Preparación del entorno» en el
    Overview): fijar `JAVA_HOME`/`Path` a JDK 21 en PowerShell y confirmar la versión **antes** de
    construir.
  - Ejecutar `./mvnw clean verify` sobre la rama **tal como está, sin ninguna modificación**, para
    fijar el estado de referencia del proyecto antes de empezar.
  - SI el build ya falla sin cambios, **DETENERSE y reportar la falla** (qué módulo/prueba falla y
    el mensaje) **antes** de realizar cualquier otro trabajo de esta historia; no continuar con las
    tareas siguientes hasta que el baseline esté verde o la falla preexistente quede reportada.
  - Esta tarea solo ejecuta un comando (no escribe código), y por eso se admite como primera tarea.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - _Requisitos: 8.9 (JDK 21, `./mvnw clean verify`); rutaun-contexto.md, CONTRIBUTING.md_

- [ ] 2. Añadir `EstudianteId` al módulo `compartido`
  - Crear `src/main/java/co/edu/unal/rutaun/compartido/EstudianteId.java`: `record` inmutable
    `EstudianteId(UUID valor)` validado con `ArgumentChecks.obligatorio(valor, "valor")` y fábrica
    `nuevo()` que genera un `UUID.randomUUID()` (simetría con `ProgramaId`).
  - Es una identidad tipada pura reutilizable por varios contextos; no depende de Spring.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 1.3, 7.1; Design › Data Models (`EstudianteId`), Design Decisions (`EstudianteId` en `compartido`); SUP-2, SUP-7_

- [ ] 3. Extender la fachada `ConsultaNormativaFacade` con la exigencia de libre elección (commit de `normativa`, 1/5)
  - Añadir a la interfaz de la raíz de `normativa`
    (`src/main/java/co/edu/unal/rutaun/normativa/ConsultaNormativaFacade.java`) el método
    **explícito** (sin `default`, para obligar a la implementación real a proveerlo):
    `Optional<Creditos> exigenciaDeLibreEleccion(ProgramaId programa)`, con javadoc: vacío si el
    programa no tiene consolidado vigente o si este no tiene componente de libre elección.
  - **Esta tarea y las tareas 4, 5, 6 y 7 forman un único commit lógico del módulo `normativa`**: son
    cambios separados y consecutivos del cambio de `avance`, agrupados para poder commitearse aparte.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 3.3, 4.1–4.3; Design › Adición mínima a `normativa`, Design Decisions (exigencia expuesta por la fachada); SUP-5, I6, I8_

- [ ] 4. Implementar la exigencia en `ConsultaNormativaService` (commit de `normativa`, 2/5)
  - En `src/main/java/co/edu/unal/rutaun/normativa/aplicacion/ConsultaNormativaService.java`,
    implementar `exigenciaDeLibreEleccion(ProgramaId)`: reconocer el `ComponenteDeLibreEleccion` del
    consolidado vigente (lógica que el servicio ya usa en `categoria(...)`) y exponer
    `exigencia().exigidos()` como `Creditos`; devolver `Optional.empty()` si no hay consolidado
    vigente o no hay componente de libre elección. `avance` nunca importa `normativa.dominio`.
  - Parte del commit lógico de `normativa` (tareas 3 → 4 → 5 → 6 → 7), consecutivo y separado de `avance`.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 3.3, 4.1–4.3; Design › Adición mínima a `normativa`; SUP-5, I6, I8_

- [ ] 5. Actualizar los dobles e implementadores de `ConsultaNormativaFacade` en pruebas (commit de `normativa`, 3/5)
  - Añadir el nuevo método a **todas** las implementaciones de la fachada, para que la suite compile:
    - `src/test/java/co/edu/unal/rutaun/soporte/ConsultaNormativaFalsa.java` (doble compartido; debe
      permitir configurar exigencia presente/ausente para las pruebas 8.2 y 8.5).
    - la `ConsultaNormativaFacade` anónima en
      `src/test/java/co/edu/unal/rutaun/normativa/web/ReglasDelProgramaEstadosTest.java`.
    - la clase interna `SoloReglasQueYaNoRigen` y la `ConsultaNormativaFacade` anónima en
      `src/test/java/co/edu/unal/rutaun/normativa/aplicacion/ConsultaDeReglasOrchestratorTest.java`.
    - cualquier otra implementación anónima `new ConsultaNormativaFacade() {...}` que la compilación
      detecte en la suite al añadir el método.
  - Parte del commit lógico de `normativa` (consecutivo con las tareas 3, 4, 6 y 7, separable del
    commit de `avance`).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 3.3, 4; Design › Adición mínima a `normativa` (implementaciones que hay que actualizar)_

- [ ] 6. Prueba unitaria de `exigenciaDeLibreEleccion` en `ConsultaNormativaService` (commit de `normativa`, 4/5)
  - Escribir la prueba unitaria de `ConsultaNormativaService.exigenciaDeLibreEleccion(ProgramaId)`
    (en el paquete espejo de pruebas de `normativa.aplicacion`), cubriendo los tres casos con datos
    sintéticos (Requisito 7.3 / I5), ya sea en un método único o separada en métodos claramente
    nombrados (p. ej. `uc03_req33_exigenciaDeLibreEleccionConSinComponenteYSinConsolidado` o
    `uc03_req33_exigenciaConComponenteDevuelveCreditos`,
    `uc03_req33_exigenciaSinComponenteDevuelveVacio`,
    `uc03_req33_exigenciaSinConsolidadoDevuelveVacio`):
    - (a) consolidado vigente **con** componente de libre elección ⇒ devuelve su exigencia como
      `Creditos`.
    - (b) consolidado vigente **sin** componente de libre elección ⇒ `Optional.empty()`.
    - (c) **sin** consolidado vigente ⇒ `Optional.empty()`.
  - Nombres con id del SRS, minúscula inicial, separadores `_`; datos sintéticos (Requisito 7.3 / I5).
  - Parte del commit lógico de `normativa` (consecutivo con las tareas 3, 4, 5 y 7, separable del
    commit de `avance`).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 3.3, 4.1–4.3, 7.3; Design › Adición mínima a `normativa`; SUP-5, I5, I6, I8_

- [ ] 7. Ejecutar las pruebas de `normativa` para cerrar el commit del módulo (commit de `normativa`, 5/5)
  - Ejecutar las pruebas del módulo `normativa` para confirmar que el **commit lógico separable de
    `normativa`** (tareas 3–6) queda en verde antes de pasar a `avance`, p. ej.
    `./mvnw test -Dtest="ConsultaNormativaServiceTest,ConsultaNormativaServiceIntegracionTest,ConsultaDeReglasOrchestratorTest,ConsultaDeRestriccionesOrchestratorTest,ReglasDelProgramaEstadosTest"`
    (ajustar a las clases de prueba reales del módulo `normativa`).
  - Esta tarea solo ejecuta un comando (no escribe código): valida y cierra el grupo de commit de
    `normativa`; no necesita `./mvnw spotless:apply`.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - _Requisitos: 3.3, 4.1–4.3, 8.9; Design › Adición mínima a `normativa` (grupo de commit separable)_

- [ ] 8. Crear el puerto de identidad en `puertos` y el adaptador provisional en `avance`
  - **Ubicación ya decidida** (no requiere análisis): la **interfaz del puerto**
    `IdentidadDelEstudiante` vive en `puertos`; el **adaptador provisional**
    `IdentidadFijaDeDesarrollo` vive en el módulo **`avance`** (p. ej. `avance.aplicacion` o la raíz
    de `avance`), **no** en `puertos`. Esto evita el ciclo `puertos → normativa → puertos`, porque el
    adaptador (que depende de `ConsultaNormativaFacade`) no está en `puertos`; `avance` ya depende de
    `normativa`, y `puertos` **no** depende de `avance`.
  - Crear la interfaz del puerto `IdentidadDelEstudiante` **en `puertos`**: `EstudianteId estudiante()`
    y `ProgramaId programa()` (SUP-2).
  - Crear el adaptador provisional `IdentidadFijaDeDesarrollo` **en `avance`**:
    `final class ... implements IdentidadDelEstudiante`, `@Component` + `@Profile({"dev","test"})`
    (nunca activo en producción), nombre marcado como PROVISIONAL en nombre y javadoc. No termina en
    `Impl` (`NombresTest`).
  - El adaptador **no incrusta un UUID de programa**: depende de `ConsultaNormativaFacade` (inyección
    por constructor con `ArgumentChecks.obligatorio`), llama a `programas()` y resuelve el
    `ProgramaId` por `codigoSia` de Ingeniería de Sistemas; el `EstudianteId` es un UUID sembrado fijo.
  - **Fallar rápido con mensaje claro:** si el adaptador **no** puede resolver el programa de
    Ingeniería de Sistemas vía `ConsultaNormativaFacade.programas()`, debe **lanzar**
    `IllegalStateException` con un mensaje que nombre el `codigoSia` faltante, en vez de devolver un
    `ProgramaId` nulo o basura.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 7.1; Design › Puerto de identidad, `IdentidadFijaDeDesarrollo` (condición 2), Design Decisions (puerto en `puertos`); SUP-2, SUP-3_

- [ ] 9. Verificar la ubicación decidida con `ModulosTest` (sin ciclo tras el adaptador)
  - Ejecutar `./mvnw test -Dtest=ModulosTest` para confirmar que la ubicación decidida en la tarea 8
    (interfaz en `puertos`, adaptador en `avance`) **no introduce ciclo** ni violación de fronteras de
    módulo. Esta es la verificación del riesgo de ciclo asociado a la ubicación del adaptador.
  - SI falla por ciclo o violación relacionada con el adaptador, revisar la ubicación del adaptador en
    `avance` (no debe quedar en `puertos`). Esta tarea solo ejecuta un comando (no necesita
    `spotless:apply`).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - _Requisitos: 7.1; Design › Architecture › condición 1 (`ModulosTest`)_

- [ ] 10. Declarar el `package-info.java` del módulo `avance` (antes del dominio)
  - Crear `src/main/java/co/edu/unal/rutaun/avance/package-info.java` con
    `@ApplicationModule(displayName = "Avance", allowedDependencies = {...})`. El `avance`
    `allowedDependencies` incluye: `normativa`, `periodoencurso`, `compartido`, `utilidades` y
    **`puertos`**. `avance` depende de `puertos` **porque el adaptador `IdentidadFijaDeDesarrollo`
    (ubicado en `avance`) implementa la interfaz del puerto `IdentidadDelEstudiante` que vive en
    `puertos`**; esto **no** es un ciclo porque `puertos` **no** depende de `avance`.
  - Este descriptor del módulo `avance` se declara **antes de escribir cualquier código de dominio de
    `avance`** (tareas 12 en adelante), para que las fronteras del módulo existan desde el inicio.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso (por la creación del `package-info.java`).
  - _Requisitos: 7.1; Design › Architecture › condición 1, Overview, Design Decisions (extensibilidad)_

- [ ] 11. Verificar las fronteras del módulo con `ModulosTest` (tras el `package-info`)
  - Ejecutar `./mvnw test -Dtest=ModulosTest` (y, si aplica, `CapasTest`, `NombresTest`,
    `EntidadesTest`) para confirmar que, con el `package-info.java` y sus `allowedDependencies` ya
    declarados, las fronteras de módulo completas (incluida la dependencia `avance → puertos`), capas,
    nombres y entidades se respetan. Es una verificación distinta de la tarea 9: aquí se valida la
    frontera completa del módulo una vez existen el `package-info` y sus `allowedDependencies`.
  - SI falla, corregir `allowedDependencies`/ubicaciones y reintentar. Esta tarea solo ejecuta un
    comando (no necesita `spotless:apply`).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - _Requisitos: 7.1; Design › Architecture › condición 1 (`ModulosTest`, `CapasTest`, `NombresTest`, `EntidadesTest`)_

- [ ] 12. Implementar los value objects del dominio de `avance`
  - En `avance.dominio` crear: `LibreEleccionAprobada(Creditos creditos)` (valida en el constructor
    compacto; `suma(Creditos)` delega en `Creditos.suma`, Requisito 6.1);
    `LibreEleccionEnCurso(Creditos creditos, PeriodoAcademico periodo)` con
    `esPorActualizar(PeriodoAcademico periodoEnCurso)` = `periodo.compareTo(periodoEnCurso) < 0`
    (Requisito 5.1, S10); y el `sealed interface EvaluacionDeExigencia` con
    `Excedente(Creditos excedente)`, `DentroDeLaExigencia`, `ExigenciaNoDisponible`.
  - Sobrescribir `toString()` seguro en `LibreEleccionAprobada` y `LibreEleccionEnCurso` para **no**
    exponer los conteos de créditos (Requisito 7.2 / I5): los `record` no pueden quedarse con el
    `toString()` generado.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 1.2, 5.1, 6.1, 7.2; Design › Value objects del dominio; S10, I5_

- [ ] 13. Implementar el agregado raíz `AvanceDeLibreEleccion`
  - En `avance.dominio`, crear la raíz con campos `estudiante` (`EstudianteId`), `programa`
    (`ProgramaId`), `aprobados` (`LibreEleccionAprobada`), `enCurso`
    (`Optional<LibreEleccionEnCurso>`), `versionConsolidado` (`OptionalInt`). Métodos puros:
    `registrarVacio(EstudianteId, ProgramaId)` (aprobados = 0, sin en curso, Requisito 1.4);
    `reemplazarAprobados(Creditos)` (**reemplaza**, Requisito 1.1);
    `sumarMateriaFueraDeLaMalla(Creditos)` (**suma**, Requisito 6.1);
    `registrarEnCurso(Creditos, PeriodoAcademico)` (reemplaza en curso con el periodo, Requisito 1.2);
    `tienePorActualizar(PeriodoAcademico)` (Requisito 5.1); `creditosQueCuentan(PeriodoAcademico)`
    (aprobados + en curso por actualizar, Requisito 5.3);
    `evaluar(Optional<Creditos> exigencia, PeriodoAcademico)` → `EvaluacionDeExigencia`
    (vacía ⇒ `ExigenciaNoDisponible` Requisito 4; ≤ ⇒ `DentroDeLaExigencia` Requisito 3.4; supera ⇒
    `Excedente` Requisito 3.1); `fijarVersionConsolidado(int)` / `sinVersionConsolidado()`
    (Requisito 1.3, 4); `reconstituir(...)` sin eventos. El dominio no conoce Spring ni fachadas.
  - Sobrescribir `toString()` seguro en el agregado (sin créditos ni `EstudianteId`, Requisito 7.2).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 1.1, 1.2, 1.3, 1.4, 3.1, 3.4, 4, 5.1, 5.3, 6.1, 7.2; Design › `AvanceDeLibreEleccion`; S10, I5, GE 4_

- [ ] 14. Pruebas unitarias del dominio de `avance`
  - En el paquete espejo de pruebas de `avance.dominio`, escribir pruebas por ejemplo con datos
    sintéticos y nombres con id del SRS:
    - `uc03_ext4b_excedenteSobreLaExigenciaSeCalcula` — cálculo del excedente frente a la exigencia
      (8.2; Requisito 3; ext. 4b).
    - `uc03_ext3e_materiaFueraDeLaMallaSumaAAprobados` — la materia fuera de la malla **suma**
      (8.4; Requisito 6; ext. 3e).
    - `uc03_paso3_aprobadosReemplazaYMateriaFueraSuma` — registrar aprobados **reemplaza**; materia
      fuera de la malla **suma** (8.6; Requisitos 1, 6).
    - una prueba que verifique `tienePorActualizar`/`creditosQueCuentan` y `EvaluacionDeExigencia`
      (`DentroDeLaExigencia` / `ExigenciaNoDisponible`) para Requisitos 3.4, 4, 5.3.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 8.2, 8.4, 8.6, 7.3; Design › Testing Strategy › Pruebas por requisito; I5_

- [ ] 15. Implementar la persistencia de `avance` y las migraciones Flyway
  - En `avance.persistencia`, crear `AvanceDeLibreEleccionEntity implements Persistable<UUID>` con el
    patrón `@Id UUID id` + `@Transient boolean nueva` + `@PostPersist @PostLoad marcarComoGuardada()`
    (como `ProgramaEntity`/`IncidenteEntity`, `EntidadesTest`), columnas `estudiante_id`,
    `programa_id`, `creditos_aprobados` (NOT NULL), `creditos_en_curso` (nullable), `periodo_en_curso`
    (nullable, "AAAA-1"/"AAAA-2"), `version_consolidado` (nullable, Requisito 1.3 / 4); sin columna
    para el estudiante en logs (Requisito 7.2). Crear
    `AvanceDeLibreEleccionRepository extends JpaRepository<..., UUID>` con
    `Optional<AvanceDeLibreEleccionEntity> findByEstudianteIdAndProgramaId(UUID estudiante, UUID programa)`.
  - Antes de fijar el número, re-ejecutar `git fetch` y
    `git ls-tree -r origin/develop -- src/main/resources/db/migration` para confirmar que la próxima
    versión de producción sigue siendo `V3` (hoy existen `V1__esquema.sql` y `V2__incidente.sql`).
  - Crear la migración de producción `src/main/resources/db/migration/V3__avance_libre_eleccion.sql`
    con la tabla `avance_libre_eleccion` y la restricción
    `UNIQUE (estudiante_id, programa_id)` (I5, Requisito 7.1), en el estilo de `V2__incidente.sql`.
  - Crear la migración de humo `src/test/resources/db/humo/V1__avance_libre_eleccion.sql` (siguiente
    número de la **serie de humo**, que arranca en `V0__humo.sql`; **no** `V3`), replicando el mismo
    DDL para el H2 en memoria. No crear `src/test/resources/semilla/` (`SemillaDeSistemasTest`).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 1.3, 4, 7.1, 7.2; Design › Persistencia, Entidad JPA y patrón de concurrencia, Flyway migration (condición 4); EntidadesTest_

- [ ] 16. Implementar el servicio de aplicación `RegistroDeLibreEleccionService`
  - En `avance.aplicacion`, crear el `@Service` con inyección solo por constructor (`final`,
    `ArgumentChecks.obligatorio`) de `IdentidadDelEstudiante`, `ConsultaNormativaFacade`,
    `PeriodoEnCursoFacade` y `AvanceDeLibreEleccionRepository`; `@Transactional` en los métodos que
    modifican. Definir los resultados sellados `RegistroDeLibreEleccion` (`Registrado(EvaluacionDeExigenciaVista)`,
    `Bloqueado(PeriodoAcademico)`) y la vista `EvaluacionDeExigenciaVista` (`Excedente(Creditos)`,
    `DentroDeLaExigencia`, `ExigenciaNoDisponible`), con `toString()` seguro (Requisito 7.2).
  - Implementar `registrarAprobados(Creditos)` (Requisito 1.1), `registrarEnCurso(Creditos)`
    (obtiene `periodoEnCurso.actual()`; si `tienePorActualizar` ⇒ `Bloqueado` sin guardar, Requisito
    5.1; si no, registra y evalúa, Requisito 5.2), `sumarMateriaFueraDeLaMalla(Creditos)`
    (Requisito 6.1, 6.3) y una **consulta de solo lectura** para el GET que carga el avance (o lo
    trata como 0 si no existe, Requisito 1.4), resuelve la exigencia con `exigenciaDeLibreEleccion(programa)`
    y devuelve la `EvaluacionDeExigenciaVista` actual (excedente evaluado tanto en GET como en POST).
  - Patrón **cargar-o-crear** con `findByEstudianteIdAndProgramaId`: si existe, **reutilizar el `id`**
    de la fila y actualizar (respetar `UNIQUE`); si no, crear con `id` nuevo. Mapear entidad ↔ dominio
    en el servicio. Resolver versión del consolidado: con consolidado ⇒ fija versión; sin consolidado
    ⇒ `ExigenciaNoDisponible`, guarda igual y sin versión (Requisitos 1.3, 4).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 1.1, 1.2, 1.3, 1.4, 3.1, 3.4, 4, 5.1, 5.2, 5.3, 6.1, 6.3, 7.1, 7.2; Design › Aplicación, Resultados sellados, Design Decisions (reutilizar id, toString seguro)_

- [ ] 17. Pruebas unitarias del servicio de aplicación
  - Con Mockito y dobles (según `docs/proceso/pruebas.md`): `ConsultaNormativaFalsa` con y sin
    consolidado, `PeriodoEnCursoFacade` con periodo fijo y un `IdentidadDelEstudiante` falso con
    `EstudianteId`+`ProgramaId` sintéticos. Escribir:
    - `uc03_ext2c_bloqueaEnCursoConPorActualizar` — bloquea el en curso del periodo cuando hay por
      actualizar (8.3; Requisito 5; ext. 2c).
    - `uc03_ext4b_sinConsolidadoGuardaYNoCalculaExcedente` — guarda, no calcula excedente, no asume
      exigencia por defecto, registra sin versión (8.5; Requisito 4; ext. 4b).
  - Nombres con id del SRS, minúscula inicial, `_`; datos sintéticos (Requisito 7.3 / I5).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 8.3, 8.5, 7.3; Design › Testing Strategy; ext. 2c, ext. 4b, I5_

- [ ] 18. Implementar el parser `ParseoDeCreditos` y su prueba unitaria directa
  - Crear `ParseoDeCreditos` (sin framework, en `avance.web` o paquete de apoyo de la capa web) que
    convierte `String` → `Creditos` válido o un error de validación (`Optional<Creditos>` o resultado
    sellado con el mensaje «se requiere un entero mayor o igual a 0»), rechazando negativo, decimal,
    vacío y texto no numérico (`Creditos` ya rechaza negativos; el parser rechaza decimal/vacío/texto).
    Es la única fuente de la validación de la extensión 4a.
  - Escribir la prueba unitaria directa (sin MockMvc)
    `uc03_ext4a_creditosNegativoDecimalVacioTextoSeRechazan` que verifica los cuatro casos inválidos y
    que un entero ≥ 0 se acepta; datos sintéticos (8.1; Requisito 2; ext. 4a).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 2.1, 2.2, 2.3, 6.2, 8.1, 7.3; Design › Parseo del entero (Requisito 8.1), Design Decisions (validación en el borde)_

- [ ] 19. Implementar el controlador web y la plantilla Thymeleaf
  - Crear `AvanceDeLibreEleccionController` (`@Controller`) con las rutas:
    `GET /estudiante/avance/libre-eleccion` (muestra créditos actuales —0 si no hay, Requisito 1.4— y
    el estado de excedente **derivado del avance guardado en cada GET**, Requisito 3.1),
    `POST .../aprobados` (Requisito 1.1), `POST .../en-curso` (Requisito 1.2, 5; puede `Bloqueado`),
    `POST .../materia-fuera-de-la-malla` (Requisito 6.1), todas con **Post/Redirect/Get** al GET.
    Los tres POST reutilizan `ParseoDeCreditos`: si el valor es inválido, señalan el campo, conservan
    el resto y **no** invocan al servicio (Requisitos 2.1, 2.2, 6.2); el dueño lo fija el puerto de
    identidad, nunca la URL ni el formulario (Requisito 7.1). `switch` exhaustivo sobre el resultado
    sellado para `Registrado`(`Excedente`/`DentroDeLaExigencia`/`ExigenciaNoDisponible`) y `Bloqueado`
    (mensaje que solo informa y remite a otra historia, Requisito 5.1 / SUP-8).
  - Crear la plantilla `src/main/resources/templates/estudiante/libre-eleccion.html` (crea la carpeta
    `templates/estudiante/`), con el formulario de la materia fuera de la malla y el fragmento
    `layout/aviso-no-verifica.html` (regla de oro 5).
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 1.1, 1.2, 1.4, 2.1, 2.2, 3.1, 4, 5.1, 6.1, 6.2, 7.1; Design › Web, Rutas, Plantilla Thymeleaf; SUP-8, GE 5_

- [ ] 20. Prueba web con MockMvc
  - Escribir `uc03_hu03_formularioSenalaInvalidoMuestraExcedenteYBloqueo` con MockMvc que verifica el
    comportamiento visible: el campo inválido señalado, el `Excedente_De_Libre_Eleccion` mostrado y el
    mensaje de bloqueo. Sustituir la identidad con un `@Bean @Primary IdentidadDelEstudiante` de prueba
    (patrón ya usado por las pruebas web de `normativa`) y dobles para las fachadas; datos sintéticos.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 8.7, 2.1, 3.1, 5.1, 7.3; Design › Testing Strategy; I5_

- [ ] 21. Prueba de integración de extremo a extremo en H2
  - Escribir `uc03_hu03_registroDeExtremoAExtremoEnH2`, etiquetada `@Tag("integracion")`, que recorre
    un flujo completo de registro con persistencia real (H2 en memoria) bajo el perfil **`test`**,
    usando el **adaptador provisional** `IdentidadFijaDeDesarrollo` (disponible por `@Profile("test")`)
    y las migraciones de humo. Datos sintéticos (Requisito 7.3 / I5).
  - **Fallback determinista:** SI el adaptador provisional **no** encuentra el programa de Ingeniería
    de Sistemas en la base de **pruebas** (lanzaría `IllegalStateException`, ver tarea 8), la prueba
    debe suministrar un `@Bean @Primary IdentidadDelEstudiante` fijo (patrón que ya usan las pruebas
    web de `normativa`) para que la prueba de extremo a extremo sea determinista e independiente del
    estado de la base.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - Ejecutar `./mvnw spotless:apply` como último sub-paso.
  - _Requisitos: 8.8, 7.3; GE 1, GE 4; Design › Testing Strategy (integración y perfil `test`); I5_

- [ ] 22. Verificación final y inventario de cambios por módulo
  - Ejecutar la suite completa con `./mvnw clean verify` sobre JDK 21 y confirmar que pasa
    (Requisito 8.9). Esta tarea solo ejecuta comandos (no necesita `spotless:apply`).
  - Producir la **lista de archivos modificados agrupada por módulo** (inventario para revisión y
    commit), esperada según el diseño:
    - **avance**: `package-info.java`; el adaptador provisional `IdentidadFijaDeDesarrollo`; web:
      `AvanceDeLibreEleccionController`, plantilla
      `templates/estudiante/libre-eleccion.html`, `ParseoDeCreditos`; aplicacion:
      `RegistroDeLibreEleccionService` + resultados sellados (`RegistroDeLibreEleccion`,
      `EvaluacionDeExigenciaVista`) + mapeo entidad↔dominio; dominio: agregado
      `AvanceDeLibreEleccion`, value objects (`LibreEleccionAprobada`, `LibreEleccionEnCurso`),
      sealed `EvaluacionDeExigencia`; persistencia: `AvanceDeLibreEleccionEntity`,
      `AvanceDeLibreEleccionRepository`; más las migraciones Flyway de producción
      (`V3__avance_libre_eleccion.sql`) y de humo (`V1__avance_libre_eleccion.sql`); y las pruebas
      (dominio, servicio, parser, web, integración).
    - **normativa**: método `exigenciaDeLibreEleccion` en `ConsultaNormativaFacade`, su
      implementación en `ConsultaNormativaService`, la nueva prueba unitaria de
      `exigenciaDeLibreEleccion` y los dobles/implementadores de prueba actualizados
      (`ConsultaNormativaFalsa`, las anónimas de `ReglasDelProgramaEstadosTest`,
      `SoloReglasQueYaNoRigen` y la anónima de `ConsultaDeReglasOrchestratorTest`).
    - **puertos**: la interfaz del puerto `IdentidadDelEstudiante` (el adaptador provisional
      `IdentidadFijaDeDesarrollo` se lista bajo **avance**, su ubicación decidida).
    - **compartido**: `EstudianteId`.
  - Recordatorio: fijar JDK 21 (ver Overview) antes de `./mvnw`.
  - _Requisitos: 8.9; Design › Data Models, Puerto de identidad, Adición mínima a `normativa`, Flyway migration; condición 6_

## Notes

- Ninguna tarea está marcada como opcional: todas las pruebas (8.1–8.9) son obligatorias (condición 4)
  y no se usa el marcador `*`.
- El diseño omite la sección Correctness Properties a propósito, por lo que no hay tareas de pruebas
  basadas en propiedades; se usan pruebas por ejemplo, una web (MockMvc) y una de integración (H2).
- Las tareas 3, 4, 5, 6 y 7 forman un **commit lógico separado y consecutivo** del módulo `normativa`,
  para poder committearlo aparte del trabajo de `avance` (condición 2). La tarea 6 añade la **nueva
  prueba unitaria** de `ConsultaNormativaService.exigenciaDeLibreEleccion` (tres casos: con componente,
  sin componente, sin consolidado) y la tarea 7 **ejecuta las pruebas de `normativa`** para dejar el
  grupo en verde antes de pasar a `avance`.
- La **ubicación ya está decidida** (no hay tarea de análisis de ciclo): la interfaz del puerto
  `IdentidadDelEstudiante` queda en `puertos` y el adaptador provisional `IdentidadFijaDeDesarrollo`
  queda en `avance`. Esto evita el ciclo `puertos → normativa → puertos`, porque el adaptador (que
  depende de `ConsultaNormativaFacade`) no vive en `puertos`. Como el adaptador vive en `avance` e
  implementa el puerto, `avance` depende de `puertos` en `allowedDependencies`; **no** es ciclo porque
  `puertos` no depende de `avance`.
- Hay **dos corridas de `ModulosTest`** y verifican cosas distintas: la tarea 9 (tras crear el
  adaptador) confirma que la ubicación no introduce ciclo; la tarea 11 (tras el `package-info`)
  confirma las fronteras completas del módulo una vez existen el `package-info` y sus
  `allowedDependencies` (incluida `avance → puertos`).
- El `package-info.java` del módulo `avance` (tarea 10) se declara **antes del dominio** de `avance`
  (tareas 12 en adelante), para que las fronteras del módulo existan desde el inicio del trabajo de
  `avance`. La tarea final (22) solo ejecuta `./mvnw clean verify` y produce el inventario; **no**
  crea el `package-info`.
- El adaptador `IdentidadFijaDeDesarrollo` **falla rápido** con `IllegalStateException` y mensaje que
  nombra el `codigoSia` faltante si no resuelve el programa de Sistemas (tarea 8); la prueba de
  integración (tarea 21) añade un `@Bean @Primary IdentidadDelEstudiante` fijo como fallback
  determinista si la base de pruebas no contiene ese programa.
- **JDK 21 antes de cada `./mvnw`:** como cada comando corre en una shell nueva, el entorno no
  persiste; hay que fijar `JAVA_HOME`/`Path` a JDK 21 y verificar `java -version` antes de cada
  `./mvnw clean verify`, `./mvnw test ...` y `./mvnw spotless:apply` (ver «Preparación del entorno»
  en el Overview). Cada tarea con `./mvnw` lleva un recordatorio corto.
- Cada tarea que toca código Java termina con `./mvnw spotless:apply` (condición 5); las tareas de
  solo comando (1, 7, 9, 11, 22) no lo requieren.
- Cada tarea referencia los IDs de requisito (Requisito 1..8 y sus criterios) y los elementos de
  diseño y SRS (UC03 ext. 4a/4b/2c/3e, S7, S10, GE 4, I5, Requisito 7.2) que implementa.

## Task Dependency Graph

```json
{
  "waves": [
    { "id": 0, "tasks": ["1"] },
    { "id": 1, "tasks": ["2"] },
    { "id": 2, "tasks": ["3"] },
    { "id": 3, "tasks": ["4", "5"] },
    { "id": 4, "tasks": ["6"] },
    { "id": 5, "tasks": ["7"] },
    { "id": 6, "tasks": ["8"] },
    { "id": 7, "tasks": ["9"] },
    { "id": 8, "tasks": ["10"] },
    { "id": 9, "tasks": ["11"] },
    { "id": 10, "tasks": ["12"] },
    { "id": 11, "tasks": ["13"] },
    { "id": 12, "tasks": ["14", "15"] },
    { "id": 13, "tasks": ["16"] },
    { "id": 14, "tasks": ["17", "18"] },
    { "id": 15, "tasks": ["19"] },
    { "id": 16, "tasks": ["20", "21"] },
    { "id": 17, "tasks": ["22"] }
  ]
}
```
