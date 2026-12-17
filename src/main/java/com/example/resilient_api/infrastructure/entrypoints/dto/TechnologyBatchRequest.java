package com.example.resilient_api.infrastructure.entrypoints.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record TechnologyBatchRequest(
        @ArraySchema(minItems = 1, maxItems = 100, arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED),
                schema = @Schema(type = "integer", format = "int64", minimum = "1"))
        @JsonDeserialize(contentUsing = StrictTechnologyIdDeserializer.class)
        List<Long> ids) { }
