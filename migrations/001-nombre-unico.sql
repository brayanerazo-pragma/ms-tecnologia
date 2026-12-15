-- Resuelve duplicados segun TRIM(nombre) COLLATE utf8mb4_0900_as_ci antes de ejecutarlo.
-- Primero se crea el indice para que los duplicados impidan modificar los datos.
ALTER TABLE technologies
    ADD UNIQUE INDEX technologies_nombre_normalizado_unique
    ((TRIM(nombre) COLLATE utf8mb4_0900_as_ci));

UPDATE technologies SET nombre = TRIM(nombre);

ALTER TABLE technologies
    MODIFY nombre VARCHAR(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL;
