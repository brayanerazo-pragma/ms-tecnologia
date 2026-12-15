package com.example.resilient_api.infrastructure.adapters.persistenceadapter;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.exceptions.TechnicalException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.mapper.TechnologyEntityMapper;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.repository.TechnologyRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public class TechnologyPersistenceAdapter implements TechnologyPersistencePort {
    private final TechnologyRepository repository;
    private final TechnologyEntityMapper mapper;

    public TechnologyPersistenceAdapter(TechnologyRepository repository, TechnologyEntityMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Mono<Boolean> existsByName(String nombre) {
        return repository.existsByNombre(nombre);
    }

    @Override
    public Mono<Technology> save(Technology technology) {
        return repository.save(mapper.toNewEntity(technology))
                .map(mapper::toDomain)
                .onErrorMap(BusinessException.class,
                        ex -> new TechnicalException(ex, TechnicalMessage.INTERNAL_ERROR_IN_ADAPTERS))
                .onErrorMap(DuplicateKeyException.class,
                        ex -> new BusinessException(ex, TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS));
    }

    @Override
    public Mono<Technology> findById(Long id) {
        return repository.findById(id)
                .map(mapper::toDomain)
                .onErrorMap(BusinessException.class,
                        ex -> new TechnicalException(ex, TechnicalMessage.INTERNAL_ERROR_IN_ADAPTERS));
    }
}
