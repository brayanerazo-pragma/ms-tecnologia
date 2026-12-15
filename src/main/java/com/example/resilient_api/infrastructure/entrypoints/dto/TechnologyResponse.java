package com.example.resilient_api.infrastructure.entrypoints.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TechnologyResponse(
        @Schema(example = "1", requiredMode = Schema.RequiredMode.REQUIRED) Long id,
        @Schema(example = "Java", maxLength = 50, requiredMode = Schema.RequiredMode.REQUIRED) String nombre,
        @Schema(example = "Lenguaje de programacion", maxLength = 90, requiredMode = Schema.RequiredMode.REQUIRED)
        String descripcion) {
}
