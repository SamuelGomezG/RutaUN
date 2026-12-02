# Design Document

Diseño de **UC03-HU03 (#15) · Registrar créditos de libre elección**. Satisface
`requirements.md` (aprobado) y respeta las convenciones de RutaUN de `AGENTS.md`,
`CONTRIBUTING.md` y `docs/proceso/pruebas.md`.

Todo el vocabulario del dominio y la interfaz van en español, con el glosario del SRS. Los
identificadores de tipos y campos son **solo ASCII** (sin tildes ni eñes), como exige
`NombresTest`. Los encabezados de sección en inglés son los canónicos que exige el validador de
formato; el contenido está en español.

Trazabilidad general: UC03-HU03, extensiones UC03 4a/4b/2c/3e, supuestos S7 y S10, garantía de
éxito GE 4, invariante de privacidad I5 (Ley 1581 de 2012) e issue #15.

---

## Overview

Esta funcionalidad crea un **módulo `avance` nuevo y mínimo** (SUP-1) cuyo único agregado,
`AvanceDeLibreEleccion`, guarda para un estudiante los **créditos de libre elección aprobados** y
los **créditos de libre elección en curso** (con el periodo en que se registraron), asociados a su
`EstudianteId`, a su `ProgramaId` y, cuando existe, a la versión del consolidado vigente
(Requisito 1).

El módulo reutiliza bloques existentes sin rediseñarlos (SUP-7): `Creditos`, `PeriodoAcademico` y
`ProgramaId` de `compartido`. Obtiene dos datos de otros contextos **solo por sus fachadas
públicas**:

- la **exigencia de libre elección** del consolidado vigente, por
  `ConsultaNormativaFacade` de `normativa` (SUP-5, Requisito 3.3); y
- el **periodo en curso**, por `PeriodoEnCursoFacade` de `periodoencurso` (SUP-6, Requisito 1.2).

La identidad del estudiante (su `EstudianteId` y su `ProgramaId`) llega por un **puerto de
identidad** porque todavía no hay login ni sesión real (SUP-2, SUP-3); esta funcionalidad aporta
solo una **implementación provisional** marcada como tal, que se reemplazará cuando llegue la
sesión real.

Nada de lo que muestra RutaUN es inscripción ni autorización (regla de oro 5); los avisos de
excedente y de bloqueo solo informan.

**Qué queda fuera de alcance** (declarado en los supuestos del requisito): el avance completo de
materias (UC03-HU01, #13), marcar materias, el control de concurrencia al guardar el avance
completo, el plan vigente (GM 5), la sesión/login real y la resolución de los créditos en curso por
actualizar (UC03-HU07, #19 — SUP-8). Esta propiedad de UC03-HU07 (#19) se verificó contra el SRS
(`docs/requisitos/casos/UC03-registrar-avance-en-la-malla.md`): su criterio cubre resolver los
créditos de libre elección pasándolos a aprobados o quitándolos (ext. 2c), así que la referencia de
SUP-8 a UC03-HU07 es correcta y no se cambia. El diseño del agregado deja preparada la extensión para
UC03-HU01 sin rehacerlo (ver «Extensibilidad del agregado»).

---

## Architecture

### Ubicación en la arquitectura modular por capas

El módulo `avance` es un paquete de primer nivel (`co.edu.unal.rutaun.avance`), un módulo de
Spring Modulith más. Sigue las cuatro capas con dependencias **solo hacia abajo**
(`web` → `aplicacion`/`dominio` → `persistencia`; todas usan `utilidades`), igual que `normativa`:

```
co.edu.unal.rutaun.avance
├─ package-info.java                 @ApplicationModule(allowedDependencies = {...})
├─ (raíz = API del módulo)           — por ahora HU03 no expone fachada para otros módulos
├─ web/                              AvanceDeLibreEleccionController (MVC, Thymeleaf, PRG)
├─ aplicacion/                       RegistroDeLibreEleccionService (orquesta fachadas + repo)
│                                    + resultados sellados (RegistroDeLibreEleccion, …)
├─ dominio/                          AvanceDeLibreEleccion (raíz del agregado), value objects
└─ persistencia/                     AvanceDeLibreEleccionEntity + AvanceDeLibreEleccionRepository
```

Reglas de capa que `CapasTest` verifica y que este diseño respeta:

- `avance.dominio` **no** conoce Spring, ni `persistencia`, ni `web`, ni los módulos `normativa` o
  `periodoencurso`, ni `puertos`. Solo usa `compartido` y `utilidades`.
- `avance.persistencia` no importa clases de negocio (`dominio` ni `aplicacion`) ni la presentación.
- Solo `avance.aplicacion` usa el repositorio de Spring Data y llama a las fachadas y al puerto de
  identidad. `avance.web` no toca persistencia ni Spring Data: pide todo al servicio de aplicación.

### Condición 1 · Fronteras de módulo y cumplimiento de Modulith/ArchUnit

El `package-info.java` del módulo debe declarar:

```java
@ApplicationModule(
    displayName = "Avance",
    allowedDependencies = {"compartido", "normativa", "periodoencurso", "utilidades", "puertos"})
package co.edu.unal.rutaun.avance;
```

Justificación de cada dependencia permitida:

| Dependencia permitida | Por qué | Quién la usa en `avance` |
| --- | --- | --- |
| `compartido` | Reutiliza `Creditos`, `PeriodoAcademico`, `ProgramaId` y el nuevo `EstudianteId` (SUP-7, SUP-2). | dominio, aplicacion, web |
| `normativa` | Obtiene la exigencia de libre elección del consolidado vigente por `ConsultaNormativaFacade` (SUP-5, Requisito 3.3). | solo aplicacion |
| `periodoencurso` | Obtiene el periodo en curso por `PeriodoEnCursoFacade` (SUP-6, Requisito 1.2). | solo aplicacion |
| `utilidades` | `ArgumentChecks` para validar value objects y entidades. | dominio, aplicacion, web, persistencia |
| `puertos` | El puerto de identidad vive en `puertos` (ver condición 2), y su adaptador Spring también. | solo aplicacion (y el adaptador, que es de `puertos`) |

**`ModulosTest`** (`ApplicationModules.of(RutaUnApplication.class).verify()`) exige que lo que un
módulo importe de otro sea un tipo de la **raíz** del módulo (su API pública), no un subpaquete
interno. Se cumple porque:

- `ConsultaNormativaFacade`, `ConsolidadoVista` y la vista nueva de exigencia (ver condición 2 de
  normativa en Data Models) viven en la **raíz** de `normativa`; `avance` nunca importa
  `normativa.dominio` ni `normativa.persistencia`.
- `PeriodoEnCursoFacade` y `PeriodoAcademico` viven en la raíz de `periodoencurso` y de
  `compartido`.
- `IdentidadDelEstudiante` (el puerto) vive en `puertos`, módulo `OPEN`.

**`CapasTest`** se cumple con la distribución de capas de arriba: las fachadas, el repositorio y el
puerto los usa **solo** `avance.aplicacion`; el dominio queda libre de Spring y de otros módulos.

**`NombresTest`** se cumple: ningún tipo termina en `Impl` (el adaptador provisional se llama
`IdentidadFijaDeDesarrollo`, no `...Impl`) y todos los identificadores son ASCII
(`EstudianteId`, `AvanceDeLibreEleccion`, `LibreEleccionEnCurso`…).

**`EntidadesTest`** se cumple: `AvanceDeLibreEleccionEntity` implementa `Persistable<UUID>` con el
mismo patrón que `ProgramaEntity`/`IncidenteEntity` (ver «Data Models»).

### Diagrama de colaboración (módulos, capas, fachadas y puertos)

```mermaid
flowchart TD
    subgraph avance["Módulo avance"]
        W["web\nAvanceDeLibreEleccionController\n(MVC, PRG, switch sellado)"]
        A["aplicacion\nRegistroDeLibreEleccionService\n@Transactional"]
        D["dominio\nAvanceDeLibreEleccion (raíz)\nLibreEleccionAprobada, LibreEleccionEnCurso,\nEvaluacionDeExigencia"]
        P["persistencia\nAvanceDeLibreEleccionEntity\nAvanceDeLibreEleccionRepository"]
        W --> A
        A --> D
        A --> P
    end

    subgraph puertos["puertos (OPEN)"]
        IP["IdentidadDelEstudiante (puerto)"]
        IPA["IdentidadFijaDeDesarrollo\n(adaptador PROVISIONAL, @Component)"]
        IPA -.implementa.-> IP
    end

    subgraph normativa["normativa"]
        NF["ConsultaNormativaFacade\n(+ exigenciaDeLibreEleccion)"]
    end

    subgraph periodo["periodoencurso"]
        PF["PeriodoEnCursoFacade"]
    end

    subgraph compartido["compartido"]
        C["Creditos · PeriodoAcademico\nProgramaId · EstudianteId (nuevo)"]
    end

    A --> IP
    A --> NF
    A --> PF
    D --> C
    A --> C
    W --> C
```

Arista por arista: el controlador solo habla con el servicio; el servicio orquesta el puerto de
identidad, las dos fachadas y el repositorio, y aplica la lógica sobre el agregado del dominio; el
dominio solo depende de `compartido`. Ningún contexto llama a otro por una clase interna.

---

## Components and Interfaces

### Dominio (`avance.dominio`) — sin Spring, sin otros módulos

#### `AvanceDeLibreEleccion` (raíz del agregado)

Agregado que guarda, para un estudiante, los créditos de libre elección aprobados y los en curso.
Se crea con fábricas que validan (`registrar...`) y se reconstruye desde la base con
`reconstituir(...)` sin emitir eventos (convención de agregados de AGENTS.md).

Campos (todos ASCII; value objects inmutables):

| Campo | Tipo | Significado | Requisito |
| --- | --- | --- | --- |
| `estudiante` | `EstudianteId` | dueño del avance (identidad del puerto) | 1.3, 7.1 |
| `programa` | `ProgramaId` | programa del estudiante (identidad del puerto) | 1.3 |
| `aprobados` | `LibreEleccionAprobada` | créditos aprobados declarados | 1.1 |
| `enCurso` | `Optional<LibreEleccionEnCurso>` | créditos en curso + periodo del registro | 1.2, 5 |
| `versionConsolidado` | `OptionalInt` | versión del consolidado contra la que se registró | 1.3, 4 |

Comportamiento (métodos puros del dominio; no conocen fachadas):

- `registrarVacio(EstudianteId, ProgramaId)` → agregado con aprobados = 0 y sin en curso
  (Requisito 1.4: el estudiante que aún no registró se trata como 0).
- `reemplazarAprobados(Creditos)` → devuelve un avance con los aprobados **reemplazados**
  (Requisito 1.1). Es «reemplaza», no «suma».
- `sumarMateriaFueraDeLaMalla(Creditos)` → **suma** esos créditos a los aprobados (Requisito 6.1).
  Es la única entrada que suma en vez de reemplazar; modela la parte de libre elección de S7/UC03
  ext. 3e sin crear el tipo `MateriaReconocida` (SUP-4).
- `registrarEnCurso(Creditos, PeriodoAcademico periodoEnCurso)` → reemplaza los créditos en curso
  con el `PeriodoAcademico` del registro (Requisito 1.2). El dominio **no** decide el bloqueo por
  sí mismo porque necesita el periodo en curso externo; expone en cambio:
- `tienePorActualizar(PeriodoAcademico periodoEnCurso)` → `boolean`: hay créditos en curso
  registrados en un periodo **anterior** al periodo en curso (Requisito 5.1, S10).
- `creditosQueCuentan(PeriodoAcademico periodoEnCurso)` → `Creditos`: aprobados **más** los en
  curso por actualizar, que S10 cuenta como aprobados (Requisito 5.3). Es la suma que se compara
  con la exigencia.
- `fijarVersionConsolidado(int)` / `sinVersionConsolidado()` → asocian o no la versión según exista
  consolidado vigente (Requisito 1.3, 4).
- `reconstituir(EstudianteId, ProgramaId, LibreEleccionAprobada, Optional<LibreEleccionEnCurso>, OptionalInt)`
  → rearma el agregado desde la base, sin eventos.

Invariante protegido en las fábricas: nunca expone colecciones mutables; las referencias cruzadas
son por identificador tipado (`EstudianteId`, `ProgramaId`). El cálculo del bloqueo y del excedente
recibe el periodo en curso y la exigencia como **parámetros** (los trae el servicio), para que el
dominio no dependa de las fachadas.

**Regla dura de privacidad en `toString()` (Requisito 7.2, I5).** El agregado
`AvanceDeLibreEleccion`, los value objects que llevan datos sensibles (`LibreEleccionAprobada`,
`LibreEleccionEnCurso`, `EstudianteId`) y los tipos de resultado sellados
(`RegistroDeLibreEleccion.Registrado`/`Bloqueado`, `EvaluacionDeExigenciaVista.Excedente`/…)
**DEBEN** sobrescribir `toString()` de forma que **no** expongan ni los conteos de créditos ni el
`EstudianteId`, porque son datos personales (Requisito 7.2 / I5, Ley 1581 de 2012) y no pueden
filtrarse a logs ni a mensajes de diagnóstico. Esto es crítico porque Java **genera
automáticamente** un `toString()` en los `record` que imprime **todos** sus componentes; por tanto
estos `record` tienen que sobrescribir `toString()` a una forma segura (por ejemplo, solo una
etiqueta del tipo —`"AvanceDeLibreEleccion"`, `"LibreEleccionEnCurso"`— sin los valores sensibles).
La prueba de privacidad verifica que los créditos no aparecen en los logs.

#### Value objects del dominio

- `LibreEleccionAprobada(Creditos creditos)` — `record` inmutable; valida en el constructor compacto
  con `ArgumentChecks.obligatorio`. Envuelve `Creditos`, que ya garantiza entero ≥ 0 (Requisito
  2.3). Expone `suma(Creditos)` delegando en `Creditos.suma` (Requisito 6.1).
- `LibreEleccionEnCurso(Creditos creditos, PeriodoAcademico periodo)` — `record` inmutable; guarda
  los créditos en curso **y el periodo del registro** (Requisito 1.2, GE 4, GE/I6). Método
  `esPorActualizar(PeriodoAcademico periodoEnCurso)` → `periodo.compareTo(periodoEnCurso) < 0`
  (Requisito 5.1, S10).
- `EvaluacionDeExigencia` — resultado del cálculo del excedente dentro del dominio, como
  `sealed interface` (ver Error Handling): `Excedente(Creditos excedente)`,
  `DentroDeLaExigencia`, `ExigenciaNoDisponible`. Lo produce un método puro
  `AvanceDeLibreEleccion.evaluar(Optional<Creditos> exigencia, PeriodoAcademico periodoEnCurso)`:
  - exigencia vacía ⇒ `ExigenciaNoDisponible` (Requisito 4.2, 4.3: no inventa valor por defecto);
  - `creditosQueCuentan(...) + enCurso del periodo ≤ exigencia` ⇒ `DentroDeLaExigencia` (Requisito
    3.4);
  - si supera ⇒ `Excedente` con la diferencia (Requisito 3.1).

#### `EstudianteId` (nuevo value object, en `compartido`)

Vive en `compartido`, por analogía con `ProgramaId` (ambos son identidades tipadas reutilizadas
por varios contextos). Es un `record` inmutable validado:

```java
package co.edu.unal.rutaun.compartido;

import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.UUID;

/** Identificador tipado de un estudiante: un UUID. Reutilizable por los contextos de negocio. */
public record EstudianteId(UUID valor) {

  /** Rechaza un valor nulo. */
  public EstudianteId {
    ArgumentChecks.obligatorio(valor, "valor");
  }

  /** Genera el identificador de un estudiante nuevo. */
  public static EstudianteId nuevo() {
    return new EstudianteId(UUID.randomUUID());
  }
}
```

### Puerto de identidad (condición 2)

#### `IdentidadDelEstudiante` (puerto, en `puertos`)

Se ubica en **`puertos`**, no en la raíz de `avance`, porque la identidad autenticada del estudiante
es **transversal**: la necesitarán también el plan de carrera, la sesión y el resto de UC03, igual
que `DomainEventPublisher` es transversal. Es coherente con la regla de AGENTS.md: los puertos que
reciben contextos distintos viven en `puertos` con sus adaptadores (que sí pueden usar Spring),
mientras el dominio no importa `puertos`.

```java
package co.edu.unal.rutaun.puertos;

import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ProgramaId;

/**
 * Identidad del estudiante autenticado (SUP-2): entrega su {@link EstudianteId} y su {@link
 * ProgramaId}. Mientras no exista login ni sesión real, la aporta un adaptador provisional.
 */
public interface IdentidadDelEstudiante {

  /** El estudiante autenticado. */
  EstudianteId estudiante();

  /** El programa del estudiante autenticado. */
  ProgramaId programa();
}
```

Devuelve ambos valores (SUP-2). `avance.aplicacion` depende de esta interfaz, nunca de cómo se
resuelve la identidad.

#### `IdentidadFijaDeDesarrollo` (adaptador **provisional**, en `puertos`)

Adaptador Spring (`@Component final class ... implements IdentidadDelEstudiante`), marcado como
**PROVISIONAL** en el nombre y en el javadoc. Se reemplazará cuando llegue la sesión/login real
(SUP-2, SUP-3). No se filtra al dominio: solo lo inyecta el servicio de aplicación.

Dos restricciones de diseño sobre este adaptador:

1. **Solo activo en `dev` y `test`, nunca en producción.** Lleva `@Profile({"dev", "test"})` además
   de `@Component`, de modo que el contenedor **no** lo registra bajo el perfil de producción. Así,
   una identidad fija de desarrollo jamás llega a un despliegue real; cuando exista la sesión/login
   real, su adaptador (sin ese `@Profile`) será el único activo en producción. El `@Tag("integracion")`
   del flujo de extremo a extremo corre bajo el perfil `test` (ver Testing Strategy), por lo que
   este adaptador queda disponible en esa prueba.
2. **Sin UUID de programa fijo en el código: el `ProgramaId` se resuelve por código SIA.** En lugar
   de incrustar el UUID del programa (un dato que depende de la semilla y se rompería si cambia), el
   adaptador **depende de `ConsultaNormativaFacade`** (inyección por constructor), llama a
   `programas()` —que devuelve `ProgramaVista` con el código SIA— y busca el programa de Ingeniería
   de Sistemas por su `codigoSia` conocido, usando su `ProgramaId` real. El `EstudianteId`, en
   cambio, sí es un UUID sembrado fijo (es aceptable: el estudiante de desarrollo no existe en la
   normativa). Que un adaptador de `puertos` dependa de `ConsultaNormativaFacade` es correcto:
   `puertos` es un módulo **OPEN** y sus adaptadores pueden usar Spring y las fachadas públicas de
   otros módulos (el dominio sigue sin importar `puertos`).

```java
package co.edu.unal.rutaun.puertos;

import co.edu.unal.rutaun.compartido.EstudianteId;
import co.edu.unal.rutaun.compartido.ProgramaId;
import co.edu.unal.rutaun.normativa.ConsultaNormativaFacade;
import co.edu.unal.rutaun.utilidades.ArgumentChecks;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * PROVISIONAL (SUP-2, SUP-3): entrega una identidad fija de desarrollo mientras no existan login ni
 * sesión. Solo activa en los perfiles {@code dev} y {@code test}; nunca en producción. Se reemplaza
 * por el adaptador real de la sesión.
 */
@Component
@Profile({"dev", "test"})
final class IdentidadFijaDeDesarrollo implements IdentidadDelEstudiante {

  /** Código SIA del programa de Ingeniería de Sistemas sembrado (nunca un UUID incrustado). */
  private static final String CODIGO_SIA_SISTEMAS = "2879";

  /** Estudiante de desarrollo: UUID sembrado fijo (no existe en la normativa; es aceptable). */
  private static final EstudianteId ESTUDIANTE =
      new EstudianteId(UUID.fromString("00000000-0000-0000-0000-0000000000a1"));

  private final ConsultaNormativaFacade normativa;

  IdentidadFijaDeDesarrollo(ConsultaNormativaFacade normativa) {
    this.normativa = ArgumentChecks.obligatorio(normativa, "normativa");
  }

  @Override
  public EstudianteId estudiante() {
    return ESTUDIANTE;
  }

  @Override
  public ProgramaId programa() {
    return normativa.programas().stream()
        .filter(p -> CODIGO_SIA_SISTEMAS.equals(p.codigoSia()))
        .map(ProgramaVista::id)
        .findFirst()
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "No hay programa sembrado con código SIA " + CODIGO_SIA_SISTEMAS));
  }
}
```

> Alternativa considerada: sembrar directamente un `ProgramaId` (UUID) fijo en el adaptador. Se
> descarta como diseño primario porque acopla el adaptador al valor concreto de la semilla; la
> resolución por código SIA contra la fachada no incrusta ningún UUID de programa y sobrevive a
> cambios de la semilla mientras el código SIA se conserve. Lo esencial en ambos casos: el valor es
> provisional, vive en `puertos` (no en el dominio) y el adaptador solo existe en `dev`/`test`.

### Aplicación (`avance.aplicacion`)

#### `RegistroDeLibreEleccionService` — orquestador que guarda el agregado

`@Service` con `@Transactional` en los métodos que modifican (convención: `@Transactional` en los
servicios que modifican). Inyección **solo por constructor**, dependencias `final`:

```java
@Service
public class RegistroDeLibreEleccionService {
  private final IdentidadDelEstudiante identidad;        // puertos
  private final ConsultaNormativaFacade normativa;       // normativa (raíz)
  private final PeriodoEnCursoFacade periodoEnCurso;     // periodoencurso (raíz)
  private final AvanceDeLibreEleccionRepository avances;  // persistencia
  // ctor con ArgumentChecks.obligatorio(...)
}
```

Responsabilidades (una por caso del requisito), devolviendo **resultados sellados** (nunca
excepciones para las extensiones del SRS):

- `registrarAprobados(Creditos)` (Requisito 1.1): carga o crea el avance del estudiante de
  `identidad`, llama `reemplazarAprobados`, resuelve versión del consolidado (ver abajo), guarda y
  devuelve el resultado con la evaluación de exigencia.

**Flujo cargar-o-crear y reutilización del id en la actualización (restricción `UNIQUE`).** Todo
método que guarda sigue el mismo patrón: `findByEstudianteIdAndProgramaId(estudiante, programa)`
para buscar la fila existente. **Si existe**, el servicio **reutiliza el `id` de esa fila** (mapea
los cambios sobre la entidad conservando su id): es una **actualización**, no un insert. **Si no
existe**, crea una entidad nueva con un `id` nuevo (`UUID.randomUUID()`). Reutilizar el id al
actualizar es obligatorio para **no chocar con la restricción `UNIQUE (estudiante_id, programa_id)`**
ni crear una fila duplicada: generar un `id` nuevo para el mismo par estudiante/programa produciría
un segundo registro que viola esa restricción. Esto se apoya en el patrón `Persistable`: una entidad
**encontrada** no está «nueva» (`isNew()` falso tras `@PostLoad marcarComoGuardada()`), por lo que
Spring Data hace un `merge`/update y no un insert; una entidad recién creada sí está «nueva» y se
inserta. (Ver «Entidad JPA y patrón de concurrencia» en Data Models.)
- `registrarEnCurso(Creditos)` (Requisito 1.2, 5): obtiene `periodoEnCurso.actual()`; si
  `avance.tienePorActualizar(actual)` ⇒ devuelve `Bloqueado` (Requisito 5.1) **sin** guardar; si no,
  `registrarEnCurso(creditos, actual)`, guarda y evalúa (Requisito 5.2).
- `sumarMateriaFueraDeLaMalla(Creditos)` (Requisito 6.1): `sumarMateriaFueraDeLaMalla`, guarda y
  evalúa (Requisito 6.3: entra en la suma del excedente).
- La **evaluación de exigencia** resuelve la exigencia con
  `normativa.consolidadoVigente(programa)` + la nueva vista de exigencia de libre elección (Data
  Models). Si no hay consolidado o no tiene componente de libre elección, la exigencia es
  `Optional.empty()` ⇒ el dominio devuelve `ExigenciaNoDisponible` (Requisito 4) y el servicio
  guarda igual (Requisito 4.1) y asocia el registro **sin** versión (Requisito 1.3). Si hay
  consolidado, asocia la versión (Requisito 1.3).

La **validación del entero de créditos** (Requisito 2) ocurre **antes** de llegar al dominio: el
controlador convierte la entrada de texto a `Creditos`; un valor negativo/decimal/vacío/no numérico
no construye `Creditos` y el servicio **no se invoca**, de modo que el avance guardado queda intacto
(Requisito 2.1, 2.2). `Creditos` ya rechaza negativos; el parseo rechaza decimal/vacío/texto.

#### Resultados sellados (`sealed interface`)

```java
public sealed interface RegistroDeLibreEleccion {
  /** Se guardó; trae la evaluación de la exigencia para la vista (excedente / dentro / no disponible). */
  record Registrado(EvaluacionDeExigenciaVista evaluacion) implements RegistroDeLibreEleccion {}
  /** UC03 ext. 2c / Requisito 5.1: hay créditos en curso por actualizar; no se registró el en curso. */
  record Bloqueado(PeriodoAcademico periodoEnCurso) implements RegistroDeLibreEleccion {}
}
```

`EvaluacionDeExigenciaVista` es la vista de presentación del resultado del dominio: `Excedente`
(con `Creditos`), `DentroDeLaExigencia`, `ExigenciaNoDisponible`. El controlador hace un `switch`
exhaustivo sobre ella.

### Web (`avance.web`)

#### `AvanceDeLibreEleccionController`

`@Controller` Thymeleaf. Un `GET` muestra el formulario con los créditos actuales (Requisito 1.4
cuando no hay nada: 0). Los `POST` aplican **Post/Redirect/Get**: tras un POST exitoso, redirige al
GET (convención PRG de AGENTS.md).

**El excedente/evaluación de exigencia se calcula también en el GET, a partir del avance guardado.**
El `GET` no depende del flash de un POST previo para mostrar el excedente: en **cada** render carga
el `AvanceDeLibreEleccion` almacenado del estudiante, resuelve la exigencia por la fachada
(`exigenciaDeLibreEleccion(programa)`), evalúa y muestra el estado actual
(excedente / dentro de la exigencia / exigencia no disponible). Así, el **Requisito 3.1** (ver el
excedente y el aviso de que para el plan solo cuentan los exigidos) se cumple **siempre que se ve la
página**, no solo justo después de un POST. El flash tras un POST solo transmite el **feedback de la
acción recién ejecutada** (p. ej. «registrado» o el mensaje de bloqueo); la vista persistente del
excedente se **deriva en cada GET** del avance guardado. El servicio expone, para ese GET, una
consulta de solo lectura que carga el avance (o lo trata como 0 si no existe, Requisito 1.4),
resuelve la exigencia y devuelve la `EvaluacionDeExigenciaVista` actual.

Tras un POST, el controlador hace el `switch` exhaustivo sobre el resultado sellado:

- `Registrado` con `Excedente` ⇒ en el modelo (vía flash tras el redirect) el excedente y el aviso
  «para el plan solo se cuentan los créditos exigidos» (Requisito 3.1), más el «Aviso de lo que
  RutaUN no verifica» (regla de oro 5).
- `Registrado` con `DentroDeLaExigencia` ⇒ guardado sin excedente (Requisito 3.4).
- `Registrado` con `ExigenciaNoDisponible` ⇒ guardado, sin excedente, sin exigencia inventada
  (Requisito 4).
- `Bloqueado` ⇒ **no** se registró el en curso; muestra el mensaje que informa que existen créditos
  de libre elección en curso por actualizar de un periodo anterior y que por eso no se puede
  registrar la libre elección en curso del periodo, remitiendo la resolución a otra historia
  (Requisito 5.1, SUP-8). Solo informa.

Validación de formulario (Requisito 2.1): el campo inválido se señala con el mensaje «se requiere un
entero mayor o igual a 0» y se conserva el resto del formulario; el avance guardado no cambia
(Requisito 2.2). El controlador construye `Creditos`/parsea el entero y, si falla, reenvía al
formulario con el error de campo (no lanza excepción de dominio para esto).

Privacidad (Requisito 7.1): el controlador **no** recibe el `EstudianteId` por la URL ni por el
formulario; el dueño lo determina el puerto de identidad en el servicio. Así solo se ve y modifica
el avance propio.

#### Rutas (esquema concreto)

Esquema consistente bajo el prefijo ASCII `/estudiante/avance/libre-eleccion`; palabras en español
permitidas (p. ej. `libre-eleccion`). El `GET` muestra el formulario y la vista de excedente
derivada del avance guardado; cada `POST` tiene su sub-ruta propia y redirige (PRG) al `GET`:

| Método y ruta | Acción | Parámetros del formulario | Redirección PRG |
| --- | --- | --- | --- |
| `GET /estudiante/avance/libre-eleccion` | Mostrar el formulario con los créditos actuales (0 si no hay, Requisito 1.4) y el estado de excedente derivado del avance guardado (Requisito 3.1) | — | — (render directo) |
| `POST /estudiante/avance/libre-eleccion/aprobados` | Registrar (reemplazar) créditos aprobados (Requisito 1.1) | `creditosAprobados` (texto) | redirect a `GET /estudiante/avance/libre-eleccion` |
| `POST /estudiante/avance/libre-eleccion/en-curso` | Registrar (reemplazar) créditos en curso del periodo; puede devolver `Bloqueado` (Requisito 1.2, 5) | `creditosEnCurso` (texto) | redirect al `GET` |
| `POST /estudiante/avance/libre-eleccion/materia-fuera-de-la-malla` | Sumar los créditos de una materia fuera de la malla contada como libre elección (Requisito 6.1) | `creditosMateriaFuera` (texto) | redirect al `GET` |

Se eligen **sub-rutas distintas** (en vez de un único POST con un parámetro de acción) por ser más
explícitas y fáciles de probar con MockMvc; cada una llama al método homónimo del servicio y, salvo
el bloqueo, redirige al `GET` que vuelve a derivar el excedente.

#### Plantilla Thymeleaf

Nombre y ubicación concretos: **`src/main/resources/templates/estudiante/libre-eleccion.html`**,
consistente con la convención de AGENTS.md (`templates/estudiante/` es la carpeta de las vistas del
estudiante). Incluye el fragmento `layout/aviso-no-verifica.html` (regla de oro 5). La carpeta
`templates/estudiante/` aún no existe y se crea con esta plantilla.

#### Formulario de la materia fuera de la malla (Requisito 6)

El formulario del bloque «materia fuera de la malla» tiene un único campo editable: los **créditos**
de la materia fuera de la malla (`creditosMateriaFuera`, texto). Su POST
(`/materia-fuera-de-la-malla`) parsea el texto con el parser dedicado (ver abajo): si el valor es
inválido (negativo, decimal, vacío o no numérico) **señala ese campo** con «se requiere un entero
mayor o igual a 0», conserva el resto y **no** invoca al servicio (Requisito 6.2 / ext. 4a); si es
válido, llama a `sumarMateriaFueraDeLaMalla(Creditos)` (que **suma**, no reemplaza, Requisito 6.1) y
redirige (PRG) al `GET`.

#### Parseo del entero de créditos en una clase dedicada y testeable (Requisito 8.1)

El parseo del entero **no** vive dentro del método del controlador (eso forzaría a probarlo con
MockMvc). Vive en un tipo propio, sin framework: **`ParseoDeCreditos`**, ubicado de forma que una
prueba JUnit simple pueda llamarlo directamente (p. ej. en `avance.web` o un paquete de apoyo de la
capa web). Convierte `String` → **`Creditos` válido** o un **error de validación** (p. ej.
`Optional<Creditos>` o un resultado sellado `ResultadoDeParseo` con el mensaje de campo), rechazando
negativo, decimal, vacío y texto no numérico (`Creditos` ya rechaza negativos; el parser rechaza
decimal/vacío/texto). Este parser es la **única fuente** de la validación de la extensión 4a y se
prueba **directamente** con JUnit, sin MockMvc (mapeado a `uc03_ext4a_...`). El controlador solo lo
invoca; los tres POST (aprobados, en curso, materia fuera de la malla) reutilizan el mismo parser.

### Persistencia (`avance.persistencia`)

- `AvanceDeLibreEleccionEntity` — entidad JPA (ver «Data Models»); implementa `Persistable<UUID>`.
- `AvanceDeLibreEleccionRepository extends JpaRepository<AvanceDeLibreEleccionEntity, UUID>` con
  `Optional<AvanceDeLibreEleccionEntity> findByEstudianteIdAndProgramaId(UUID estudiante, UUID programa);`
  Lo usa **solo** `avance.aplicacion`. El servicio mapea entidad ↔ dominio (el dominio no conoce la
  entidad).

---

## Data Models

### Value objects y agregado (dominio)

- `EstudianteId(UUID valor)` — `compartido`, validado (arriba).
- `LibreEleccionAprobada(Creditos creditos)`.
- `LibreEleccionEnCurso(Creditos creditos, PeriodoAcademico periodo)`.
- `AvanceDeLibreEleccion` — raíz: `EstudianteId estudiante`, `ProgramaId programa`,
  `LibreEleccionAprobada aprobados`, `Optional<LibreEleccionEnCurso> enCurso`,
  `OptionalInt versionConsolidado`.

### Adición mínima a `normativa` (dependencia de diseño, condición 2)

`ConsultaNormativaFacade` hoy devuelve `ConsolidadoVista`, que **no** expone la exigencia de libre
elección (el `ComponenteDeLibreEleccion` y su `ExigenciaCreditos` son internos de
`normativa.dominio`). Para no tocar las entrañas de `normativa` desde `avance` (ArchUnit/Modulith),
el diseño declara una **adición mínima, de solo lectura, en la superficie pública de `normativa`**:

```java
// En la raíz de normativa (API del módulo):
public interface ConsultaNormativaFacade {
  // ... métodos existentes ...

  /**
   * Los créditos de libre elección que exige el consolidado vigente del programa (Requisito 3.3).
   * Vacío si el programa no tiene consolidado vigente o si este no tiene componente de libre
   * elección (Requisito 4).
   */
  Optional<Creditos> exigenciaDeLibreEleccion(ProgramaId programa);
}
```

La implementación (`ConsultaNormativaService`, en `normativa.aplicacion`) ya sabe reconocer el
`ComponenteDeLibreEleccion` (lo usa en `categoria(...)`); solo expondrá `exigencia().exigidos()`
como `Creditos`. Alternativa equivalente: añadir un `Optional<Creditos> exigenciaDeLibreEleccion()`
a `ConsolidadoVista`. Se elige el método en la fachada por ser el cambio más pequeño y porque
mantiene a `avance` detrás de la fachada. En ambos casos **`avance` nunca importa
`normativa.dominio`**; la adición es responsabilidad del módulo `normativa`.

**Implementaciones de `ConsultaNormativaFacade` que hay que actualizar.** Añadir un método a la
interfaz obliga a que **toda** implementación lo provea; estas son las implementaciones verificadas
hoy en el repositorio:

- Producción: `src/main/java/co/edu/unal/rutaun/normativa/aplicacion/ConsultaNormativaService.java`
  (la implementación real; aquí debe devolver la exigencia del componente de libre elección del
  consolidado vigente).
- Doble de prueba compartido: `src/test/java/co/edu/unal/rutaun/soporte/ConsultaNormativaFalsa.java`.
- Implementaciones internas/anónimas en pruebas, que también deben añadir el método:
  - la `ConsultaNormativaFacade` anónima en
    `src/test/java/co/edu/unal/rutaun/normativa/web/ReglasDelProgramaEstadosTest.java`;
  - la clase interna `SoloReglasQueYaNoRigen` y la anónima en
    `src/test/java/co/edu/unal/rutaun/normativa/aplicacion/ConsultaDeReglasOrchestratorTest.java`.

Cualquier otra `new ConsultaNormativaFacade() {...}` anónima que exista en la suite de pruebas
necesitará el método también; la compilación lo detectará. **Trade-off:** se puede añadir el método
a la interfaz como `default` que devuelve `Optional.empty()`, lo que mantiene compilando a los dobles
de prueba existentes sin tocarlos, pero puede **ocultar** que una implementación real quede sin
implementar de verdad. Recomendación: método **explícito** (sin `default`) para que la implementación
de producción (`ConsultaNormativaService`) esté obligada a proveerlo; dejar el `default` solo si el
equipo prefiere minimizar los cambios en los dobles de prueba.

### Entidad JPA y patrón de concurrencia (condición de `EntidadesTest`)

Se adopta el patrón **`Persistable` + bandera `@Transient nueva`** de `ProgramaEntity`/
`IncidenteEntity` (no un `@Version`), por consistencia con el resto del repositorio y porque HU03
no actualiza concurrentemente desde dos sesiones (no hay sesión aún): basta con que **insertar una
fila nueva con una llave existente falle en vez de sobrescribir** (#140), que es justo lo que
`EntidadesTest` verifica. El control de concurrencia optimista del avance completo es de UC03-HU01,
fuera de alcance.

```java
@Entity
@Table(name = "avance_libre_eleccion")
public class AvanceDeLibreEleccionEntity implements Persistable<UUID> {
  @Id private UUID id;
  @Transient private boolean nueva = true;

  @Column(name = "estudiante_id", nullable = false) private UUID estudianteId;
  @Column(name = "programa_id", nullable = false) private UUID programaId;
  @Column(name = "creditos_aprobados", nullable = false) private int creditosAprobados;
  @Column(name = "creditos_en_curso") private Integer creditosEnCurso;        // null si no hay en curso
  @Column(name = "periodo_en_curso") private String periodoEnCurso;           // "AAAA-1"/"AAAA-2", null si no hay en curso
  @Column(name = "version_consolidado") private Integer versionConsolidado;   // null: Requisito 4

  protected AvanceDeLibreEleccionEntity() {}      // JPA
  // ctor público con todos los campos; getters; isNew()/getId(); @PostPersist @PostLoad marcarComoGuardada()
}
```

Notas: `creditosEnCurso` y `periodoEnCurso` van juntos (ambos null o ambos presentes), reflejando
`Optional<LibreEleccionEnCurso>`. `versionConsolidado` es **nullable** (Requisito 1.3 / Requisito 4:
sin consolidado, sin versión). No hay columna para el estudiante en logs (Requisito 7.2).

**Mapeo en la actualización: reutilizar el `id` de la fila existente.** Al actualizar, el servicio
`findByEstudianteIdAndProgramaId(...)`, y si encuentra la fila, **mapea los cambios sobre esa misma
entidad conservando su `id`** (entidad ya «no nueva» ⇒ `merge`/update vía `Persistable`); si no la
encuentra, crea una entidad nueva con `id` nuevo. Nunca genera un `id` nuevo para un par
estudiante/programa ya existente, para respetar `UNIQUE (estudiante_id, programa_id)` y no duplicar
filas.

### Flyway migration (condición 4)

Siguiente versión de producción: **`src/main/resources/db/migration/V3__avance_libre_eleccion.sql`**.
Las migraciones de producción en `src/main/resources/db/migration/` son hoy exactamente
`V1__esquema.sql` y `V2__incidente.sql`, así que la próxima es `V3`. Esto se verificó contra el
estado de `origin/develop` **sincronizado por última vez el 2026-11-23**; en este entorno `git fetch`
no alcanzó la red, de modo que ese es el último estado sincronizado y no el estado remoto en vivo.
Antes de implementar hay que **re-ejecutar** `git fetch` y
`git ls-tree -r origin/develop -- src/main/resources/db/migration` para confirmar que no aterrizó
una migración nueva entretanto (y, si aterrizó, recalcular el número `V3`→`V4`). El archivo va en SQL
estándar, con el estilo de `V2__incidente.sql` (llaves UUID, tipos explícitos, `NOT NULL` donde
corresponde):

```sql
CREATE TABLE avance_libre_eleccion (
    id                    UUID          PRIMARY KEY,
    estudiante_id         UUID          NOT NULL,
    programa_id           UUID          NOT NULL,
    creditos_aprobados    INT           NOT NULL,
    creditos_en_curso     INT,
    periodo_en_curso      VARCHAR(6),
    version_consolidado   INT
);

-- Un avance de libre elección por estudiante y programa (I5, Requisito 7.1): el dueño es único.
ALTER TABLE avance_libre_eleccion
    ADD CONSTRAINT uq_avance_libre_eleccion_estudiante_programa
    UNIQUE (estudiante_id, programa_id);
```

Las pruebas de integración corren con el perfil `test` y las migraciones de
**`src/test/resources/db/humo/`** (pruebas.md). Esa ubicación de Flyway en pruebas usa una **serie de
versiones separada** de la de producción (`V1`/`V2`): su único archivo hoy es `V0__humo.sql`, no la
serie `V1`/`V2`. Por eso la migración de humo **no** debe numerarse `V3` (ese número pertenece a la
serie de producción y la serie de humo arranca en `V0`); el número correcto es **el siguiente de la
serie de humo**, es decir **`src/test/resources/db/humo/V1__avance_libre_eleccion.sql`** (el que
sigue a `V0__humo.sql`). Ese archivo **replica el mismo DDL** que la migración de producción para que
la tabla exista en el H2 en memoria de la prueba de integración (Requisito 8.8). (Alternativa:
extender `V0__humo.sql`; se prefiere el archivo con el siguiente número por mantener cada DDL en su
propia migración, consistente con la convención de la serie de producción.)
`src/test/resources/semilla/` no debe crearse (lo detecta `SemillaDeSistemasTest`).

---

## Error Handling

Las **extensiones del SRS son resultados, no excepciones** (AGENTS.md); las excepciones quedan para
fallas reales.

| Caso | Mecanismo | Resultado visible | Requisito / SRS |
| --- | --- | --- | --- |
| Créditos inválidos (negativo, decimal, vacío, no numérico) | El controlador no logra construir `Creditos`/parsear el entero; reenvía al formulario con error de campo; el servicio no se invoca | Campo señalado, «se requiere un entero mayor o igual a 0», resto conservado, avance guardado intacto | Requisito 2.1, 2.2; UC03 ext. 4a |
| Excedente sobre la exigencia | `EvaluacionDeExigencia.Excedente` (resultado del dominio) → vista `Excedente`, derivada del avance guardado en **cada GET** (no solo tras un POST) | Muestra el excedente y avisa que para el plan solo cuentan los exigidos cada vez que se ve la página; los créditos se guardan tal como se declararon | Requisito 3.1, 3.2; UC03 ext. 4b |
| En curso por actualizar (periodo anterior) | `RegistroDeLibreEleccion.Bloqueado` (no se guarda el en curso) | Mensaje de bloqueo que solo informa y remite a otra historia (SUP-8) | Requisito 5.1; UC03 ext. 2c; S10 |
| Sin consolidado vigente o sin componente de libre elección | exigencia `Optional.empty()` → `ExigenciaNoDisponible` | Guarda los créditos, no calcula excedente, no asume exigencia por defecto, registra sin versión | Requisito 4.1–4.3, 1.3; UC03 ext. 4b; I6, I8 |
| Privacidad | El dueño lo fija el puerto de identidad (no la URL/formulario); el agregado, los value objects sensibles (`LibreEleccionAprobada`, `LibreEleccionEnCurso`, `EstudianteId`) y los resultados sellados sobrescriben `toString()` para no exponer créditos ni `EstudianteId` (los `record` no pueden quedarse con el `toString()` generado) | Solo el dueño ve/modifica su avance; ni créditos ni `EstudianteId` en logs | Requisito 7.1, 7.2; I5 |
| Falla real (p. ej. BD caída, id de camino mal formado) | Excepción / `ResponseStatusException` como en `RestriccionesController` | Error HTTP estándar | — |

---

## Testing Strategy

Enfoque dual: unitarias de dominio sin Spring (JUnit 6 + AssertJ), orquestador con Mockito y
fachadas/puerto falsos o simulados, web con MockMvc, e integración con H2 en memoria. La clase de
prueba se llama como la unidad probada + `Test`, en el paquete espejo. Cada prueba lleva en su
nombre el **ID del SRS** que verifica, inicia en minúscula y separa con `_`
(`uc03_ext4a_creditosNegativosSeRechazan`). Datos **sintéticos** en `soporte/`; nunca datos
personales reales (Requisito 7.3, I5, regla de oro 7).

### Property-Based Testing

Esta historia es, en su núcleo, **validación de entero, reglas CRUD de reemplazo/suma y un cálculo
simple de excedente/bloqueo sobre datos del dominio**. No es un parser, serializador ni algoritmo
con un espacio de entradas amplio del que surjan propiedades universales de alto valor; el SRS pide
explícitamente **pruebas por ejemplo** concretas (Requisito 8.1–8.8). Por eso se **omite la sección
Correctness Properties** y no se usa PBT: se cubre con unitarias por ejemplo/caso límite, una prueba
web y una de integración, que es justo lo que exige el Requisito 8. `Creditos` (el entero no
negativo) ya está probado en `compartido`.

### Pruebas por requisito (Requisito 8)

| Prueba | Nivel | Verifica | Mapea a |
| --- | --- | --- | --- |
| `uc03_ext4a_creditosNegativoDecimalVacioTextoSeRechazan` | unitaria (validación entrada) | negativo, decimal, vacío y texto se rechazan; el resto se conserva | 8.1; Requisito 2; ext. 4a |
| `uc03_ext4b_excedenteSobreLaExigenciaSeCalcula` | unitaria dominio | cálculo del excedente frente a la exigencia | 8.2; Requisito 3; ext. 4b |
| `uc03_ext2c_bloqueaEnCursoConPorActualizar` | unitaria dominio/servicio (Clock/periodo fijo) | bloquea el en curso del periodo cuando hay por actualizar | 8.3; Requisito 5; ext. 2c |
| `uc03_ext3e_materiaFueraDeLaMallaSumaAAprobados` | unitaria dominio | suma (no reemplaza) de la materia fuera de la malla a aprobados | 8.4; Requisito 6; ext. 3e |
| `uc03_ext4b_sinConsolidadoGuardaYNoCalculaExcedente` | unitaria servicio (normativa falsa sin consolidado) | guarda, no calcula excedente, no asume exigencia por defecto | 8.5; Requisito 4; ext. 4b |
| `uc03_paso3_aprobadosReemplazaYMateriaFueraSuma` | unitaria dominio | registrar de nuevo **reemplaza**; materia fuera de la malla **suma** | 8.6; Requisito 1, 6 |
| `uc03_hu03_formularioSenalaInvalidoMuestraExcedenteYBloqueo` | web (MockMvc) | campo inválido señalado, excedente mostrado y mensaje de bloqueo | 8.7; Requisitos 2, 3, 5 |
| `uc03_hu03_registroDeExtremoAExtremoEnH2` | integración `@Tag("integracion")` | flujo completo de registro con persistencia real (H2 en memoria) | 8.8; GE 1, GE 4 |

Dobles de prueba (según `docs/proceso/pruebas.md`): una `ConsultaNormativaFalsa`/mock para la
exigencia (con y sin consolidado, con y sin componente de libre elección), un `PeriodoEnCursoFacade`
simulado con periodo fijo y un `IdentidadDelEstudiante` falso que entrega un `EstudianteId`+
`ProgramaId` sintéticos. El orquestador se prueba con Mockito y periodo fijo.

**Prueba de integración y el perfil `test`.** La prueba `@Tag("integracion")` de extremo a extremo
corre bajo el perfil **`test`** (según `docs/proceso/pruebas.md`, las pruebas de integración usan
`application-test.yml`). Como `IdentidadFijaDeDesarrollo` lleva `@Profile({"dev","test"})`, queda
**disponible** en esa prueba: la integración usa el **adaptador provisional real** bajo el perfil
`test` y H2 en memoria, sin stubear la identidad. Si la prueba necesita un estudiante concreto,
puede `@Import` un bean de prueba `@Primary IdentidadDelEstudiante` (el mismo patrón `@Bean @Primary`
que ya usan las pruebas web de `normativa`) para sustituir la identidad solo en ese contexto.

### Formato (condición 5)

Antes de `./mvnw verify` hay que correr **`./mvnw spotless:apply`**: Google Java Style se aplica con
Spotless y se verifica con Checkstyle, y el **build falla si algo no está formateado**. Esto es
guía para la fase de implementación; el diseño solo lo deja registrado. El conjunto completo debe
pasar con `./mvnw clean verify` sobre JDK 21 con el framework de pruebas ya presente en `pom.xml`
(Requisito 8.9).

---

## Design Decisions

- **Puerto de identidad en `puertos`, no en `avance`.** La identidad autenticada es transversal
  (la reusarán plan de carrera y el resto de UC03), igual que `DomainEventPublisher`. Ponerla en
  `avance` obligaría a otros módulos a depender de `avance` o a duplicar el puerto. Costo: `avance`
  declara `puertos` en sus `allowedDependencies`. Alternativa descartada: puerto en la raíz de
  `avance` (lo haría avance-específico, contra SUP-2 que lo describe como seam de infraestructura).
- **`EstudianteId` en `compartido`.** Simetría con `ProgramaId`; lo usarán varios contextos. Costo:
  una clase más en el núcleo compartido, aceptable por ser una identidad tipada pura.
- **Exigencia de libre elección expuesta por un método nuevo de la fachada de `normativa`**, no por
  acceso al dominio de `normativa`. Mantiene Modulith/ArchUnit en verde y deja la adición mínima y
  encapsulada en el módulo dueño del dato. Costo: una firma nueva en `ConsultaNormativaFacade` (y su
  implementación), que es responsabilidad de `normativa`.
- **`Persistable` + bandera `nueva`, no `@Version`.** Consistente con `ProgramaEntity`/
  `IncidenteEntity`; satisface `EntidadesTest` (insertar con llave existente falla) sin introducir
  bloqueo optimista que esta historia no necesita (no hay sesión concurrente aún). El control de
  concurrencia del avance completo llega con UC03-HU01.
- **Validación del entero en el borde, en un parser dedicado y testeable, no en el dominio.** La
  conversión texto → `Creditos` vive en un tipo propio sin framework (`ParseoDeCreditos`), no dentro
  del método del controlador, para poder probar negativo/decimal/vacío/texto con JUnit puro sin
  MockMvc (Requisito 8.1). Permite señalar el campo y conservar el resto del formulario (Requisito
  2.1/2.2) sin lanzar excepciones de dominio; el dominio sigue recibiendo solo `Creditos` ya válidos.
- **Reutilizar el `id` de la fila existente al actualizar.** El servicio hace cargar-o-crear
  (`findByEstudianteIdAndProgramaId`): si la fila existe, conserva su `id` y actualiza; si no, crea
  con `id` nuevo. Evita chocar con `UNIQUE (estudiante_id, programa_id)` y crear filas duplicadas, y
  encaja con el patrón `Persistable` (una entidad encontrada no es «nueva» ⇒ `merge`/update).
- **`toString()` seguro en el agregado, los value objects sensibles y los resultados sellados.** Para
  cumplir el Requisito 7.2/I5, se sobrescribe `toString()` de modo que no exponga conteos de créditos
  ni `EstudianteId`; no se deja el `toString()` que Java genera en los `record` (que imprimiría todos
  los componentes). Costo: un `toString()` explícito por tipo sensible; beneficio: ningún dato
  personal puede filtrarse a logs.
- **Adaptador de identidad provisional restringido a `dev`/`test` y sin UUID de programa.** Lleva
  `@Profile({"dev","test"})` (nunca activo en producción) y resuelve el `ProgramaId` por código SIA
  contra `ConsultaNormativaFacade`, en vez de incrustar un UUID de programa; el `EstudianteId` sí es
  un UUID sembrado fijo. Es correcto que un adaptador de `puertos` (módulo OPEN) use Spring y la
  fachada de `normativa`.
- **Extensibilidad para UC03-HU01 (condición 3).** La raíz del agregado es el `AvanceDeLibreEleccion`
  del estudiante, identificado por `EstudianteId` (+`ProgramaId`), con la libre elección como **un
  componente**. UC03-HU01 (ver la malla con el estado de cada materia, #13) podrá añadir **más
  adelante** un componente de materias (p. ej. un `EstadoDeMaterias` con su propia tabla
  `avance_materia`) **sin reescribir** lo de HU03: la tabla `avance_libre_eleccion` es separada y la
  identidad del dueño ya es la del avance. Esta historia **no** diseña HU01; solo deja el agregado
  y el esquema preparados (tablas por componente, identidad estable).
