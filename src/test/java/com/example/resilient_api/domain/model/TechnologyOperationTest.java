package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.TechnologyOperation.Kind;
import com.example.resilient_api.domain.model.TechnologyOperation.State;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TechnologyOperationTest {
    private final TechnologyBatch batch = new TechnologyBatch(UUID.randomUUID(), List.of(3L, 1L));

    @Test
    void confirmsOnlyTheSameKindAndNormalizedIds() {
        TechnologyOperation operation = new TechnologyOperation(Kind.DELETE, "1,3", State.PENDING);

        assertThat(operation.confirm(batch, Kind.DELETE)).isSameAs(operation);
        assertThatThrownBy(() -> operation.confirm(batch, Kind.RESERVE)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> operation.confirm(new TechnologyBatch(batch.operationId(), List.of(1L)), Kind.DELETE))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void releasedReservationCannotBeReservedAgain() {
        assertThat(new TechnologyOperation(Kind.RESERVE, "1,3", State.PENDING).ensureReservable()).isNotNull();
        assertThatThrownBy(() -> new TechnologyOperation(Kind.RESERVE, "1,3", State.RELEASED).ensureReservable())
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void onlyDoneOperationsAreDone() {
        assertThat(new TechnologyOperation(Kind.DELETE, "1", State.DONE).done()).isTrue();
        assertThat(new TechnologyOperation(Kind.DELETE, "1", State.PENDING).done()).isFalse();
    }
}
