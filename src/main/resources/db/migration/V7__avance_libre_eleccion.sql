-- UC03-HU03 (#15): el avance de libre elección de un estudiante en su programa.
--
-- Un solo avance por par estudiante/programa. Los créditos aprobados y en curso son enteros no
-- negativos; los créditos en curso y su periodo van juntos. La versión del consolidado queda nula
-- cuando el programa no tiene una versión vigente.
CREATE TABLE avance_libre_eleccion (
    id                    UUID        PRIMARY KEY,
    estudiante_id         UUID        NOT NULL,
    programa_id           UUID        NOT NULL,
    creditos_aprobados    INT         NOT NULL,
    creditos_en_curso     INT,
    periodo_en_curso      VARCHAR(6),
    version_consolidado   INT,
    CONSTRAINT uq_avance_estudiante_programa UNIQUE (estudiante_id, programa_id),
    CONSTRAINT ck_avance_aprobados CHECK (creditos_aprobados >= 0),
    CONSTRAINT ck_avance_en_curso CHECK (creditos_en_curso IS NULL OR creditos_en_curso >= 0),
    CONSTRAINT ck_avance_periodo CHECK (
        (creditos_en_curso IS NULL AND periodo_en_curso IS NULL)
        OR (creditos_en_curso IS NOT NULL AND periodo_en_curso IS NOT NULL))
);
