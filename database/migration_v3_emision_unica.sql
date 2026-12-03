-- Ejecutar una sola vez en el esquema de Programas, con el microservicio detenido.
-- Antes: SELECT COUNT(*) FROM transmisiones WHERE estado = 'EN_VIVO';
-- Debe ser 0 (o como maximo 1). No elimina ni modifica transmisiones existentes.
ALTER TABLE transmisiones
    ADD COLUMN emision_unica TINYINT GENERATED ALWAYS AS
        (CASE WHEN estado = 'EN_VIVO' THEN 1 ELSE NULL END) STORED,
    ADD UNIQUE KEY uq_transmision_en_vivo (emision_unica);
