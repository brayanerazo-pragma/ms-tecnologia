package com.example.resilient_api.infrastructure.entrypoints.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record TechnologyRequest(
        @Schema(description = "Nombre unico sin distinguir mayusculas; se eliminan espacios exteriores antes de validar el limite de 50 caracteres",
                requiredMode = Schema.RequiredMode.REQUIRED, example = "Java", minLength = 1)
        String nombre,
        @Schema(description = "Descripcion obligatoria, no puede contener solo espacios",
                requiredMode = Schema.RequiredMode.REQUIRED, example = "Lenguaje de programacion",
                minLength = 1, maxLength = 90)
        String descripcion) {
}
