package com.example.resilient_api.domain.api;

import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import reactor.core.publisher.Mono;

public interface TechnologyServicePort {
    Mono<Technology> register(Technology technology);
    Mono<Technology> findById(Long id);
    Mono<Void> reserveReferences(TechnologyBatch batch);
    Mono<Void> releaseReferences(TechnologyBatch batch);
    Mono<TechnologyDeletion> deleteUnreferenced(TechnologyBatch batch);
}
