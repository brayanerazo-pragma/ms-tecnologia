package com.example.resilient_api.infrastructure.entrypoints.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

public record TechnologyDeletionResponse(UUID operationId, boolean pending, List<Result> results) {
    public record Result(Long id,
                         @Schema(allowableValues = {"ELIMINADA", "CONSERVADA", "PENDIENTE"}) String status) { }
}
