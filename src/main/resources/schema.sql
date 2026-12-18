CREATE TABLE IF NOT EXISTS technologies (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_ci NOT NULL,
    descripcion VARCHAR(90) NOT NULL,
    CONSTRAINT technologies_nombre_unique UNIQUE (nombre),
    CONSTRAINT technologies_nombre_not_blank CHECK (length(trim(nombre)) > 0),
    CONSTRAINT technologies_descripcion_not_blank CHECK (length(trim(descripcion)) > 0)
);
