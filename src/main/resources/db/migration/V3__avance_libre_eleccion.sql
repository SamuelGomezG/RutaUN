CREATE TABLE avance_libre_eleccion (
    id                    UUID        PRIMARY KEY,
    estudiante_id         UUID        NOT NULL,
    programa_id           UUID        NOT NULL,
    creditos_aprobados    INT         NOT NULL,
    creditos_en_curso     INT,
    periodo_en_curso      VARCHAR(6),
    version_consolidado   INT,
    CONSTRAINT uq_avance_estudiante_programa UNIQUE (estudiante_id, programa_id)
);
