package com.example.resilient_api.domain.model;

import java.util.List;
import java.util.UUID;

public record TechnologyDeletion(UUID operationId, List<Result> results) {
    public TechnologyDeletion {
        results = List.copyOf(results);
    }

    public static TechnologyDeletion inProgress(TechnologyBatch batch) {
        return new TechnologyDeletion(batch.operationId(),
                batch.ids().stream().map(id -> new Result(id, Status.PENDIENTE)).toList());
    }

    public boolean pending() {
        return results.stream().anyMatch(result -> result.status() == Status.PENDIENTE);
    }

    public record Result(Long id, Status status) { }

    public enum Status {
        ELIMINADA, CONSERVADA, PENDIENTE;

        public static Status forReferences(long references) {
            return references > 0 ? CONSERVADA : ELIMINADA;
        }

        public boolean removesTechnology() {
            return this == ELIMINADA;
        }
    }
}
