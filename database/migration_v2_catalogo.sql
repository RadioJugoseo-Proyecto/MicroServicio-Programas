-- Radio Jugoseo
-- Migración V2: catálogo completo de programas
-- NO ejecutar hasta adaptar y respaldar el backend.

USE radiojugoseo_programas;

-- 1. Información de las fichas del frontend.
ALTER TABLE programas
    ADD COLUMN slug VARCHAR(120) NULL,
    ADD COLUMN conductor VARCHAR(100) NULL,
    ADD COLUMN imagen VARCHAR(150) NULL,
    ADD COLUMN horario_detalle VARCHAR(150) NULL,
    ADD COLUMN parrafos JSON NULL,
    ADD COLUMN caracteristicas JSON NULL;

-- Identificador único para las URLs públicas.
CREATE UNIQUE INDEX uk_programas_slug
    ON programas (slug);

-- 2. Horarios: varios días para un mismo programa.
CREATE TABLE IF NOT EXISTS programa_horarios (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    programa_id BIGINT NOT NULL,
    dia_semana VARCHAR(15) NOT NULL,
    hora_inicio TIME NOT NULL,
    hora_fin TIME NOT NULL,

    CONSTRAINT fk_horario_programa
        FOREIGN KEY (programa_id)
        REFERENCES programas(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_programa_dia_inicio
        UNIQUE (programa_id, dia_semana, hora_inicio)
);

-- 3. Conservar los horarios que ya existan.
INSERT INTO programa_horarios (
    programa_id,
    dia_semana,
    hora_inicio,
    hora_fin
)
SELECT
    p.id,
    p.dia_semana,
    p.hora_inicio,
    p.hora_fin
FROM programas p
WHERE NOT EXISTS (
    SELECT 1
    FROM programa_horarios h
    WHERE h.programa_id = p.id
      AND h.dia_semana = p.dia_semana
      AND h.hora_inicio = p.hora_inicio
);
