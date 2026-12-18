package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.model.TechnologyDeletion.Result;
import com.example.resilient_api.domain.model.TechnologyDeletion.Status;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TechnologyDeletionTest {
    @Test
    void referencesDecideWhetherTechnologyIsRemoved() {
        assertThat(Status.forReferences(0)).isEqualTo(Status.ELIMINADA);
        assertThat(Status.forReferences(2)).isEqualTo(Status.CONSERVADA);
        assertThat(Status.ELIMINADA.removesTechnology()).isTrue();
        assertThat(Status.CONSERVADA.removesTechnology()).isFalse();
    }

    @Test
    void inProgressMarksEveryRequestedTechnologyAsPending() {
        TechnologyBatch batch = new TechnologyBatch(UUID.randomUUID(), List.of(2L, 1L));
        TechnologyDeletion deletion = TechnologyDeletion.inProgress(batch);

        assertThat(deletion.operationId()).isEqualTo(batch.operationId());
        assertThat(deletion.results()).containsExactly(new Result(1L, Status.PENDIENTE), new Result(2L, Status.PENDIENTE));
        assertThat(deletion.pending()).isTrue();
        assertThat(new TechnologyDeletion(batch.operationId(), List.of(new Result(1L, Status.ELIMINADA))).pending())
                .isFalse();
    }
}
