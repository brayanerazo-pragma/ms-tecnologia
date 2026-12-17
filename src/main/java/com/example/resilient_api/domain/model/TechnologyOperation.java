package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;

public record TechnologyOperation(Kind kind, String payload, State state) {

    public TechnologyOperation confirm(TechnologyBatch batch, Kind expected) {
        if (kind != expected || !payload.equals(batch.payload())) {
            throw new BusinessException(TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT);
        }
        return this;
    }

    public TechnologyOperation ensureReservable() {
        if (state == State.RELEASED) {
            throw new BusinessException(TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT);
        }
        return this;
    }

    public boolean done() {
        return state == State.DONE;
    }

    public enum Kind { RESERVE, DELETE }

    public enum State { PENDING, RELEASED, DONE }
}
