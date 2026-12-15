package com.example.resilient_api.infrastructure.adapters.persistenceadapter.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("technologies")
public record TechnologyEntity(@Id Long id, String nombre, String descripcion) {
}
