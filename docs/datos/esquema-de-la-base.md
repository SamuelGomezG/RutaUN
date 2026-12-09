---
title: "Esquema de la base de datos"
doc_type: "datos"
depends_on:
  - formato-normativa.md
  - ../requisitos/glosario/02-normativa-consolidado.md
---

# Esquema de la base de datos

## 0′ · Cuándo cargar este archivo

Antes de escribir una migración o una consulta, al revisar qué dejó guardado una carga de normativa y al demostrar un cambio con una consulta sobre la base. Para la forma del archivo que **entra**, ve a [`formato-normativa.md`](formato-normativa.md).

Este documento es **derivado**: la fuente del esquema son las migraciones de `src/main/resources/db/migration/`. Describe las tablas como están hoy, tras `V7`; si difiere de las migraciones, mandan ellas. Las cifras y las consultas se ejecutaron el 12 de noviembre de 2026 sobre una base nueva cargada con la semilla.

## Tablas y relaciones

```mermaid
erDiagram
    programa ||--o{ version_consolidado : "tiene"
    programa ||--o{ avance_libre_eleccion : "guarda avances de"
    version_consolidado ||--o{ regla_en_version : "contiene"
    regla ||--o{ regla_en_version : "aparece en"
    norma ||--o{ regla : "trae"

    programa {
        UUID id PK
        VARCHAR nombre
        VARCHAR codigo_sia
        VARCHAR facultad
        VARCHAR facultad_codigo
    }
    norma {
        UUID id PK
        VARCHAR tipo
        VARCHAR numero
        INT anio
        VARCHAR organo_nombre
        VARCHAR organo_nivel
        VARCHAR organo_facultad_codigo
        VARCHAR organo_clave
        VARCHAR tipo_de_efecto
        DATE fecha_expedicion
        VARCHAR aplica_desde_tipo
        DATE aplica_desde_fecha
        VARCHAR aplica_desde_periodo
        VARCHAR vigente_hasta_tipo
        DATE vigente_hasta_fecha
        VARCHAR vigente_hasta_periodo
        VARCHAR tipo_alcance
        JSON alcance_detalle
    }
    regla {
        UUID id PK
        UUID norma_id FK
        VARCHAR categoria
        VARCHAR objeto
        VARCHAR enunciado
        VARCHAR fuente
        VARCHAR clasificacion
        JSON datos
    }
    version_consolidado {
        UUID id PK
        UUID programa_id FK
        INT numero
        DATE fecha
        VARCHAR motivo
        INT numero_plan_de_estudios
        DATE dia_automatico
    }
    regla_en_version {
        UUID id PK
        UUID version_id FK
        UUID regla_id FK
        VARCHAR estado
    }
    materia {
        VARCHAR codigo PK
        INT creditos
    }
    incidente {
        UUID id PK
        VARCHAR caso_de_uso
        VARCHAR paso
        VARCHAR causa
        INT conteo
        BOOLEAN atendido
    }
    avance_libre_eleccion {
        UUID id PK
        UUID estudiante_id
        UUID programa_id
        INT creditos_aprobados
        INT creditos_en_curso
        VARCHAR periodo_en_curso
        INT version_consolidado
    }
```

El diagrama muestra las columnas principales; la lista completa está en las migraciones. `materia`, `incidente` y `avance_libre_eleccion` no tienen llaves foráneas: sus identificadores se referencian por valor. Guardar no sobrescribe: guardar como nueva una fila cuyo `id` (o `codigo`, en `materia`) ya existe falla por la llave primaria, y la fila queda como estaba. Para cambiar una fila, se lee y se modifica la entidad leída ([#140](https://github.com/SamuelGomezG/RutaUN/issues/140)).

| Tabla | Una fila es | Lo que la base garantiza | Notas |
| --- | --- | --- | --- |
| `programa` | Un programa cargado | Único por `codigo_sia` | `ImportacionDeProgramasService` omite los que ya existen, así que repetir la carga no choca con la restricción |
| `norma` | Una norma incorporada | Única por `tipo`, `numero`, `anio` y `organo_clave`; `organo_facultad_codigo` existe solo si `organo_nivel` es `FACULTAD` | Por esa identificación, la importación omite una norma ya registrada (UC07 ext. 4c). `organo_clave` es el nombre sin tildes, en mayúsculas, más el código de la facultad |
| `regla` | Una regla de una norma | `norma_id` existe; `regla_afectada_id`, si lo hay, también | Las columnas comunes a toda regla, y en `datos` lo propio de su categoría. Cada momento (vigencia propia e inicio de la afectación) ocupa tres columnas: `…_tipo` (`FECHA` o `PERIODO`), `…_fecha` y `…_periodo`, y un `CHECK` exige que coincidan. Una afectación apunta a una regla o a un artículo con su norma (`norma_afectada_id` es llave foránea) |
| `version_consolidado` | Una versión del consolidado de un programa | Única por `programa_id` y `numero`; una sola `AUTOMATICO_POR_FECHA` por programa y día (S15) | Solo se agregan filas. `motivo` es `POR_INCORPORACION`, `POR_CORRECCION`, `AUTOMATICO_POR_PERIODO` o `AUTOMATICO_POR_FECHA`. `dia_automatico` repite `fecha` solo en las versiones por fecha, y queda nulo en las demás |
| `regla_en_version` | Que una regla está en una versión, y con qué estado | Única por `version_id` y `regla_id` | `estado` es `VIGENTE`, `PROGRAMADA` o `YA_NO_RIGE`. Una versión lleva las reglas de la anterior más las de la norma incorporada, así que una misma regla tiene una fila por cada versión en que está |
| `materia` | Una materia del catálogo: código y créditos | Solo la llave primaria | La importación registra las materias nuevas de las reglas de materia y rechaza un código con otros créditos (UC07 ext. 6d). El nombre vive en la regla |
| `incidente` | Un grupo de incidentes iguales sin atender | Solo la llave primaria | `conteo`, `primera_fecha` y `ultima_fecha` resumen las ocurrencias. `programa_id` y `version_consolidado` son nulos en un incidente interno |
| `avance_libre_eleccion` | Los créditos de libre elección de un estudiante en su programa (UC03-HU03) | Único por `estudiante_id` y `programa_id`; los créditos no son negativos y los en curso van con su periodo | Solo el dueño lo ve y lo modifica (I5). `creditos_aprobados` es un entero no negativo; `creditos_en_curso` y `periodo_en_curso` van juntos; `version_consolidado` es la versión vigente al registrar, o nula si no había consolidado. Cada registro reemplaza los créditos aprobados o en curso; solo la materia fuera de la malla suma |

Una base de desarrollo creada antes de #149 no se puede migrar: el nivel del órgano y el código de la facultad no se deducen de sus datos. Hay que borrar `data/` y volver a arrancar con el perfil `dev`.

## Columnas que guardan JSON

`regla.datos`, `norma.alcance_detalle`, `version_consolidado.cambios` e `incidente.elementos` son columnas `JSON`. Hibernate las escribe y las lee con el `JsonMapper` de `JsonConfig`, y su forma la definen los records de `persistencia`. La excepción es `version_consolidado.detalle_motivo`, un `VARCHAR(300)` con JSON como texto.

| Columna | Qué guarda | Ejemplo |
| --- | --- | --- |
| `regla.datos` | Los datos propios de la categoría de la regla, con su `categoria` como discriminante. Debe coincidir con la columna `categoria` | `{"categoria":"CARGA_POR_PERIODO","esquema":1,"creditos":10,"tipo":"MINIMO"}` |
| `norma.alcance_detalle` | Facultades (por código), programas, exclusiones y texto del alcance. Los programas van por su `id`, no por el código SIA del archivo | `{"esquema":1,"facultades":["ING"],"programas":["6c6d…"],"exclusiones":[],"texto":"…"}` |
| `version_consolidado.detalle_motivo` | Los datos del motivo de la versión. Excepción a la convención: es `VARCHAR(300)` con JSON como texto, no una columna JSON; el mapper limita el detalle a 300 caracteres | `{"esquema":1,"norma":"205c…","administrador":"Semilla de desarrollo"}` |
| `version_consolidado.cambios` | Los cambios respecto a la versión anterior | Hoy `null` |
| `incidente.elementos` | Los elementos involucrados, en orden | `{"esquema":1,"elementos":["2016699"]}` |

Tres cosas que no se deducen del esquema:

- **Cada JSON guardado lleva `esquema`.** Hoy solo existe la versión 1, y un valor distinto se rechaza al leer. El dominio no se serializa: los mappers de `aplicacion` convierten entre él y los records.
- **Una base creada antes de #145 no se migra.** La migración falla si `regla`, `norma` o `incidente` tienen filas, y no borra nada. En una base de desarrollo desechable, borra `data/` y vuelve a cargar la semilla. Si contiene datos que debes conservar, respáldalos antes.
- **Mientras no haya cuentas**, quien crea una versión va como texto dentro de `detalle_motivo` y `administrador_id` queda en `null`.

## Migraciones

| Archivo | Qué crea |
| --- | --- |
| `db/migration/V1__esquema.sql` | Las siete tablas de Normativa |
| `db/migration/V2__incidente.sql` | `incidente` |
| `db/migration/V3__momentos.sql` | Cada momento (vigencia propia e inicio de la afectación) como periodo o fecha, y la norma afectada con su llave foránea |
| `db/migration/V4__alinear_con_el_diseno.sql` | Restricciones de unicidad y llaves foráneas, el día de la versión automática y el retiro de `consolidado` |
| `db/migration/V5__organo_y_facultad.sql` | El código de la facultad del programa; el órgano de la norma por nombre, nivel, facultad y clave; las restricciones del órgano |
| `db/migration/V6__columnas_json.sql` | Convierte `regla.datos`, `norma.alcance_detalle`, `version_consolidado.cambios` e `incidente.elementos` a `JSON` |
| `db/migration/V7__avance_libre_eleccion.sql` | Crea `avance_libre_eleccion`, con un solo avance por par estudiante/programa (UC03-HU03) |
| `src/test/resources/db/humo/V0__humo.sql` | La tabla `humo`. Solo existe con el perfil `test` |

Flyway registra lo aplicado en la tabla `flyway_schema_history`. Cómo agregar una migración está en [`recetas.md`](../proceso/recetas.md).

## Cambios abiertos sobre el esquema

Antes de apoyarte en un detalle de una tabla, revisa si uno de estos issues lo cambia. Quien cierre uno actualiza este documento en la misma solicitud de integración.

| Issue | Qué cambia |
| --- | --- |
| [#167](https://github.com/SamuelGomezG/RutaUN/issues/167), [#168](https://github.com/SamuelGomezG/RutaUN/issues/168) y [#169](https://github.com/SamuelGomezG/RutaUN/issues/169) | Cómo se agrupan los incidentes y qué pasa con dos registros simultáneos |

## Qué deja la semilla

Con una base nueva y el perfil `dev`:

| Tabla | Filas |
| --- | --- |
| `programa` | 1 |
| `norma` | 5 |
| `regla` | 280 |
| `version_consolidado` | 5 |
| `regla_en_version` | 880 |
| `materia` | 105 |
| `incidente` | 0 |
| `avance_libre_eleccion` | 0 |

Las cinco versiones salen del orden en que se cargan los archivos ([`entorno-y-configuracion.md`](../proceso/entorno-y-configuracion.md), «Qué hace el arranque»):

| Versión | Norma incorporada | Reglas de la norma | Reglas de la versión | Versión del plan de estudios |
| --- | --- | --- | --- | --- |
| 1 | Acuerdo 003-A de 2022, Consejo Académico | 20 | 20 | 1 |
| 2 | Acuerdo 008 de 2008, Consejo Superior Universitario | 7 | 27 | 1 |
| 3 | Acuerdo 11 de 2023, Consejo de Facultad de Ingeniería | 249 | 276 | 2 |
| 4 | Acuerdo 902 de 2026, Consejo de Facultad de Ingeniería (datos de prueba) | 1 | 277 | 2 |
| 5 | Acuerdo 901 de 2026, Consejo de Facultad de Ingeniería (datos de prueba) | 3 | 280 | 2 |

Las 880 filas de `regla_en_version` son la suma de las reglas de cada versión (20 + 27 + 276 + 277 + 280). En la versión vigente (la 5), 279 quedan `VIGENTE` y 1 `PROGRAMADA`; una de las vigentes tiene `vigente_hasta`. La fecha de cada versión es el día de la carga, no la de la norma.

Las 105 materias salen de 107 reglas de materia: 2027313 y 2028837 figuran en dos agrupaciones. Una base de desarrollo cargada antes de [#155](https://github.com/SamuelGomezG/RutaUN/issues/155) conserva `materia` vacía, porque la importación omite las normas ya registradas: para llenarla hay que borrar `data/` y volver a arrancar con el perfil `dev`.

Los dos archivos `datos-de-prueba-*.json` son ficticios y llevan la marca «(datos de prueba)»; su convención está en [`formato-normativa.md`](formato-normativa.md), «Datos de prueba de la semilla».
Cada dato se retira solo cuando su caso pase a estar cubierto por una norma real: los demás se conservan, y las cifras de esta tabla y de `SemillaDeSistemasTest` se recalculan con los datos que queden; `DatosDePruebaDeLaSemillaTest` y `SoporteDeSemilla` descubren los archivos por su nombre y no fijan cifras. Retirar un archivo no limpia una base ya cargada: hay que borrar `data/` y volver a arrancar con `dev`.

Estas cifras cambian cuando cambie la semilla: [#178](https://github.com/SamuelGomezG/RutaUN/issues/178) (doce agrupaciones registradas dos veces) y [#146](https://github.com/SamuelGomezG/RutaUN/issues/146) (orden de carga). [#146](https://github.com/SamuelGomezG/RutaUN/issues/146) reordena la carga por fecha de expedición: las 280 filas de `regla` no cambian, pero las de `regla_en_version` pasan de 880 (20 + 27 + 276 + 277 + 280) a 867 (7 + 27 + 276 + 277 + 280), porque son la suma de las reglas de cada versión. `normativa/aplicacion/SemillaDeSistemasTest` fija las cifras en sus constantes: quien cambie la semilla las actualiza ahí; si el cambio toca uno de los tres acuerdos, también la prueba de #130 de `ImportacionDeNormasServiceTest`; y actualiza los conteos de `materia` y `regla_en_version` de esta tabla. Si no coinciden con lo que ves, corre las consultas de abajo y corrige esta sección.

## Consultas de inspección

H2 en archivo admite un solo proceso: **detén la aplicación** antes de consultar. El script `scripts/consultar-base.sh` envuelve la consola de H2 y usa el jar que resuelve el wrapper de Maven. Las invocaciones relativas de abajo se corren desde la raíz del repositorio:

```sh
scripts/consultar-base.sh "SELECT COUNT(*) FROM norma"
scripts/consultar-base.sh "SELECT COUNT(*) FROM norma" ruta/a/otra/base
```

Desde otro directorio, usa la ruta absoluta del script (y una ruta absoluta para la base, si la pasas):

```sh
/ruta/al/repositorio/scripts/consultar-base.sh "SELECT COUNT(*) FROM norma"
```

El script encuentra la raíz del repositorio desde su propia ubicación, abre la base en solo lectura y termina con código distinto de 0 si la consulta falla. La ruta es opcional y va sin `.mv.db`; si es relativa, se resuelve desde el directorio actual. Si la aplicación está corriendo, avisa que hay que detenerla. En Windows, incluido Git Bash, usa `scripts\consultar-base.ps1` con PowerShell: el `.sh` pasa rutas MSYS (`/c/…`, `/tmp/…`) que Java no traduce. Con la política de ejecución por defecto, PowerShell no corre scripts: habilita la sesión con `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` antes de llamarlo.

Para una sesión interactiva, la consola directa:

```sh
java -cp ~/.m2/repository/com/h2database/h2/2.4.240/h2-2.4.240.jar org.h2.tools.Shell \
  -url "jdbc:h2:file:./data/rutaun;IFEXISTS=TRUE" -user sa -password ""
```

`IFEXISTS=TRUE` evita crear una base vacía si la ruta está mal. Sin `-sql`, la consola queda interactiva.

Versiones del consolidado y cuántas reglas tiene cada una:

```sql
SELECT v.programa_id, v.numero, v.fecha, v.motivo, v.numero_plan_de_estudios, COUNT(r.id) AS reglas
FROM version_consolidado v
LEFT JOIN regla_en_version r ON r.version_id = v.id
GROUP BY v.id, v.programa_id, v.numero, v.fecha, v.motivo, v.numero_plan_de_estudios
ORDER BY v.programa_id, v.numero;
```

Normas incorporadas y cuántas reglas trajo cada una:

```sql
SELECT n.tipo, n.numero, n.anio, n.organo_nombre,
       n.aplica_desde_tipo, n.aplica_desde_fecha, n.aplica_desde_periodo,
       COUNT(r.id) AS reglas
FROM norma n
LEFT JOIN regla r ON r.norma_id = n.id
GROUP BY n.tipo, n.numero, n.anio, n.organo_nombre,
         n.aplica_desde_tipo, n.aplica_desde_fecha, n.aplica_desde_periodo
ORDER BY n.anio;
```

Reglas por categoría y clasificación:

```sql
SELECT categoria, clasificacion, COUNT(*) AS reglas
FROM regla
GROUP BY categoria, clasificacion
ORDER BY categoria, clasificacion;
```

Incidentes sin atender, del más reciente al más antiguo:

```sql
SELECT caso_de_uso, paso, causa, conteo, primera_fecha, ultima_fecha
FROM incidente
WHERE atendido = FALSE
ORDER BY ultima_fecha DESC;
```

Migraciones aplicadas. La tabla y sus columnas van entre comillas porque Flyway las crea en minúsculas:

```sql
SELECT "version", "description", "success"
FROM "flyway_schema_history"
ORDER BY "installed_rank";
```

**Privacidad.** Hoy la base solo guarda normativa e incidentes. Cuando existan avances y planes, serán datos personales (regla de oro 7): el resultado de una consulta sobre ellos no se pega en un issue, en una solicitud de integración ni en un log.
