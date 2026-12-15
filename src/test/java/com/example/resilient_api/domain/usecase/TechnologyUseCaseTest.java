package com.example.resilient_api.domain.usecase;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TechnologyUseCaseTest {
    private TechnologyPersistencePort persistence;
    private TechnologyUseCase useCase;

    @BeforeEach
    void setUp() {
        persistence = mock(TechnologyPersistencePort.class);
        useCase = new TechnologyUseCase(persistence);
    }

    @Test
    void acceptsMaximumLengthsAndIgnoresSuppliedId() {
        String nombre = "a".repeat(50);
        String descripcion = "b".repeat(90);
        when(persistence.save(new Technology(null, nombre, descripcion)))
                .thenReturn(Mono.just(new Technology(1L, nombre, descripcion)));

        StepVerifier.create(useCase.register(new Technology(42L, nombre, descripcion)))
                .expectNext(new Technology(1L, nombre, descripcion))
                .verifyComplete();
    }

    @Test
    void countsUnicodeCodePoints() {
        String nombre = "😀".repeat(50);
        when(persistence.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        StepVerifier.create(useCase.register(new Technology(null, nombre, "descripcion")))
                .expectNext(new Technology(null, nombre, "descripcion"))
                .verifyComplete();
    }

    @Test
    void rejectsMissingBlankAndOversizedFields() {
        Technology[] invalid = {
                new Technology(null, null, "descripcion"),
                new Technology(null, "   ", "descripcion"),
                new Technology(null, "a".repeat(51), "descripcion"),
                new Technology(null, "nombre", null),
                new Technology(null, "nombre", "  "),
                new Technology(null, "nombre", "b".repeat(91))
        };
        TechnicalMessage[] expected = {
                TechnicalMessage.TECHNOLOGY_NAME_REQUIRED,
                TechnicalMessage.TECHNOLOGY_NAME_REQUIRED,
                TechnicalMessage.TECHNOLOGY_NAME_TOO_LONG,
                TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED,
                TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED,
                TechnicalMessage.TECHNOLOGY_DESCRIPTION_TOO_LONG
        };
        for (int i = 0; i < invalid.length; i++) {
            TechnicalMessage message = expected[i];
            StepVerifier.create(useCase.register(invalid[i]))
                    .expectErrorSatisfies(ex -> assertEquals(message, ((BusinessException) ex).getTechnicalMessage()))
                    .verify();
        }
        StepVerifier.create(useCase.register(null))
                .expectErrorSatisfies(ex -> assertEquals(TechnicalMessage.TECHNOLOGY_BODY_REQUIRED,
                        ((BusinessException) ex).getTechnicalMessage()))
                .verify();
        verifyNoInteractions(persistence);
    }
}
