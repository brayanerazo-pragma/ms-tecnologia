CREATE TABLE IF NOT EXISTS technology_coordination (
    id INT PRIMARY KEY
) ENGINE=InnoDB;

INSERT IGNORE INTO technology_coordination (id) VALUES (1);

CREATE TABLE IF NOT EXISTS technology_operations (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    kind VARCHAR(16) NOT NULL,
    payload VARCHAR(2200) NOT NULL,
    state VARCHAR(16) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS technology_references (
    reservation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    technology_id BIGINT NOT NULL,
    PRIMARY KEY (reservation_id, technology_id),
    CONSTRAINT fk_technology_reference_operation FOREIGN KEY (reservation_id)
        REFERENCES technology_operations(id),
    CONSTRAINT fk_technology_reference FOREIGN KEY (technology_id)
        REFERENCES technologies(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS technology_deletion_results (
    operation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    technology_id BIGINT NOT NULL,
    outcome VARCHAR(16) NOT NULL,
    PRIMARY KEY (operation_id, technology_id),
    CONSTRAINT fk_technology_deletion_operation FOREIGN KEY (operation_id)
        REFERENCES technology_operations(id)
) ENGINE=InnoDB;
