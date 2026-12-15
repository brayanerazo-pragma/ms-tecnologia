package com.example.resilient_api.domain.usecase;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import reactor.core.publisher.Mono;

public class TechnologyUseCase implements TechnologyServicePort {
    private final TechnologyPersistencePort persistence;

    public TechnologyUseCase(TechnologyPersistencePort persistence) {
        this.persistence = persistence;
    }

    @Override
    public Mono<Technology> register(Technology technology) {
        return Mono.defer(() -> {
            if (technology == null) {
                return Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_BODY_REQUIRED));
            }
            if (technology.nombre() == null || technology.nombre().isBlank()) {
                return Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_NAME_REQUIRED));
            }
            String nombre = technology.nombre().strip();
            if (nombre.codePointCount(0, nombre.length()) > 50) {
                return Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_NAME_TOO_LONG));
            }
            if (technology.descripcion() == null || technology.descripcion().isBlank()) {
                return Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED));
            }
            if (technology.descripcion().codePointCount(0, technology.descripcion().length()) > 90) {
                return Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_DESCRIPTION_TOO_LONG));
            }
            return persistence.existsByName(nombre)
                    .flatMap(exists -> exists
                            ? Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS))
                            : persistence.save(new Technology(null, nombre, technology.descripcion())));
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
}
