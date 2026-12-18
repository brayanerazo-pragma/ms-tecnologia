package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public record TechnologyBatch(UUID operationId, List<Long> ids) {
    public TechnologyBatch {
        if (operationId == null || ids == null || ids.isEmpty() || ids.size() > 100
                || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BusinessException(TechnicalMessage.INVALID_TECHNOLOGY_BATCH);
        }
        ids = ids.stream().distinct().sorted().toList();
    }

    public String payload() {
        return ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }
}
