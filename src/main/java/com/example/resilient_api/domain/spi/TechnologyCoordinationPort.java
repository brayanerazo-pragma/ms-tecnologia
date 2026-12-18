package com.example.resilient_api.domain.spi;

import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import reactor.core.publisher.Mono;

public interface TechnologyCoordinationPort {
    Mono<Void> reserve(TechnologyBatch batch);
    Mono<Void> release(TechnologyBatch batch);
    Mono<TechnologyDeletion> delete(TechnologyBatch batch);
}
