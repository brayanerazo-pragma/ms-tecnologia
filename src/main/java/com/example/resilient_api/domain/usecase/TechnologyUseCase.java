package com.example.resilient_api.domain.usecase;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import com.example.resilient_api.domain.spi.TechnologyCoordinationPort;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import reactor.core.publisher.Mono;

public class TechnologyUseCase implements TechnologyServicePort {
    private final TechnologyPersistencePort persistence;
    private final TechnologyCoordinationPort coordination;

    public TechnologyUseCase(TechnologyPersistencePort persistence, TechnologyCoordinationPort coordination) {
        this.persistence = persistence;
        this.coordination = coordination;
    }

    @Override
    public Mono<Technology> register(Technology technology) {
        return Mono.defer(() -> {
            if (technology == null) {
                return Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_BODY_REQUIRED));
            }
            Technology newTechnology = technology.forRegistration();
            return persistence.existsByName(newTechnology.nombre())
                    .flatMap(exists -> Boolean.TRUE.equals(exists)
                            ? Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS))
                            : persistence.save(newTechnology));
        });
    }

    @Override
    public Mono<Technology> findById(Long id) {
        return Mono.justOrEmpty(id)
                .filter(value -> value > 0)
                .switchIfEmpty(Mono.error(new BusinessException(TechnicalMessage.INVALID_TECHNOLOGY_ID)))
                .flatMap(persistence::findById)
                .switchIfEmpty(Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_NOT_FOUND)));
    }

    @Override
    public Mono<Void> reserveReferences(TechnologyBatch batch) {
        return Mono.defer(() -> coordination.reserve(batch));
    }

    @Override
    public Mono<Void> releaseReferences(TechnologyBatch batch) {
        return Mono.defer(() -> coordination.release(batch));
    }

    @Override
    public Mono<TechnologyDeletion> deleteUnreferenced(TechnologyBatch batch) {
        return Mono.defer(() -> coordination.delete(batch));
    }
}
