package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.exceptions.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TechnologyBatchTest {
    @Test
    void normalizesWithoutTrustingTheCallerAndCopiesIds() {
        TechnologyBatch batch = new TechnologyBatch(UUID.randomUUID(), List.of(3L, 1L, 3L));
        assertThat(batch.ids()).containsExactly(1L, 3L);
        assertThat(batch.payload()).isEqualTo("1,3");
        assertThatThrownBy(() -> batch.ids().add(4L)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsInvalidInputAndEnforcesOriginalBatchLimit() {
        for (List<Long> ids : List.of(List.<Long>of(), List.of(0L), List.of(-1L),
                Arrays.asList(1L, null), LongStream.rangeClosed(1, 101).boxed().toList())) {
            assertThatThrownBy(() -> new TechnologyBatch(UUID.randomUUID(), ids))
                    .isInstanceOf(BusinessException.class);
        }
        assertThatThrownBy(() -> new TechnologyBatch(null, List.of(1L))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> new TechnologyBatch(UUID.randomUUID(), null)).isInstanceOf(BusinessException.class);
        assertThat(new TechnologyBatch(UUID.randomUUID(), LongStream.rangeClosed(1, 100).boxed().toList()).ids())
                .hasSize(100);
    }
}
