package com.example.resilient_api.infrastructure.adapters.persistenceadapter;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.exceptions.TechnicalException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.entity.TechnologyEntity;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.mapper.TechnologyEntityMapper;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.repository.TechnologyRepository;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.dao.DuplicateKeyException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class TechnologyPersistenceAdapterTest {
    private final TechnologyRepository repository = mock(TechnologyRepository.class);
    private final TechnologyPersistenceAdapter adapter = new TechnologyPersistenceAdapter(repository,
            Mappers.getMapper(TechnologyEntityMapper.class));

    @Test
    void delegatesNameExistenceCheck() {
        when(repository.existsByNombre("JAVA")).thenReturn(Mono.just(true));
        StepVerifier.create(adapter.existsByName("JAVA")).expectNext(true).verifyComplete();
    }

    @Test
    void returnsPersistedEntity() {
        when(repository.save(any(TechnologyEntity.class)))
                .thenReturn(Mono.just(new TechnologyEntity(1L, "Java", "Lenguaje")));
        StepVerifier.create(adapter.save(new Technology(null, "Java", "Lenguaje")))
                .expectNext(new Technology(1L, "Java", "Lenguaje"))
                .verifyComplete();
        verify(repository).save(new TechnologyEntity(null, "Java", "Lenguaje"));
    }

    @Test
    void translatesDuplicateKey() {
        DuplicateKeyException cause = new DuplicateKeyException("duplicate");
        when(repository.save(any(TechnologyEntity.class))).thenReturn(Mono.error(cause));
        StepVerifier.create(adapter.save(new Technology(null, "Java", "Lenguaje")))
                .expectErrorSatisfies(ex -> {
                    BusinessException businessException = assertInstanceOf(BusinessException.class, ex);
                    assertEquals(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS, businessException.getTechnicalMessage());
                    assertSame(cause, businessException.getCause());
                })
                .verify();
    }

    @Test
    void findsTechnologyById() {
        when(repository.findById(1L))
                .thenReturn(Mono.just(new TechnologyEntity(1L, "Java", "Lenguaje")));

        StepVerifier.create(adapter.findById(1L))
                .expectNext(new Technology(1L, "Java", "Lenguaje"))
                .verifyComplete();
    }

    @Test
    void treatsInvalidPersistedTechnologyAsInternalError() {
        when(repository.save(any(TechnologyEntity.class)))
                .thenReturn(Mono.just(new TechnologyEntity(1L, "", "Lenguaje")));

        StepVerifier.create(adapter.save(new Technology(null, "Java", "Lenguaje")))
                .expectErrorSatisfies(ex -> {
                    TechnicalException technicalException = assertInstanceOf(TechnicalException.class, ex);
                    assertEquals(TechnicalMessage.INTERNAL_ERROR_IN_ADAPTERS,
                            technicalException.getTechnicalMessage());
                    assertInstanceOf(BusinessException.class, technicalException.getCause());
                })
                .verify();
    }

    @Test
    void treatsInvalidTechnologyReadFromDatabaseAsInternalError() {
        when(repository.findById(1L)).thenReturn(Mono.just(new TechnologyEntity(1L, "", "Lenguaje")));
        StepVerifier.create(adapter.findById(1L))
                .expectErrorSatisfies(ex -> {
                    TechnicalException technicalException = assertInstanceOf(TechnicalException.class, ex);
                    assertEquals(TechnicalMessage.INTERNAL_ERROR_IN_ADAPTERS,
                            technicalException.getTechnicalMessage());
                    assertInstanceOf(BusinessException.class, technicalException.getCause());
                })
                .verify();
    }

    @Test
    void propagatesMissingTechnologyAndRepositoryErrors() {
        when(repository.findById(1L)).thenReturn(Mono.empty());
        when(repository.findById(2L)).thenReturn(Mono.error(new IllegalStateException("database")));
        StepVerifier.create(adapter.findById(1L)).verifyComplete();
        StepVerifier.create(adapter.findById(2L)).expectError(IllegalStateException.class).verify();
    }
}
