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
        when(persistence.existsByName(nombre)).thenReturn(Mono.just(false));
        when(persistence.save(new Technology(null, nombre, descripcion)))
                .thenReturn(Mono.just(new Technology(1L, nombre, descripcion)));

        StepVerifier.create(useCase.register(new Technology(42L, nombre, descripcion)))
                .expectNext(new Technology(1L, nombre, descripcion))
                .verifyComplete();
    }

    @Test
    void countsUnicodeCodePoints() {
        String nombre = "😀".repeat(50);
        when(persistence.existsByName(nombre)).thenReturn(Mono.just(false));
        when(persistence.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        StepVerifier.create(useCase.register(new Technology(null, nombre, "descripcion")))
                .expectNext(new Technology(null, nombre, "descripcion"))
                .verifyComplete();
    }

    @Test
    void trimsNameBeforeValidatingLengthAndSaving() {
        when(persistence.existsByName("a".repeat(50))).thenReturn(Mono.just(false));
        String nombre = "a".repeat(50) + " b";
        when(persistence.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        StepVerifier.create(useCase.register(new Technology(null, " \t" + "a".repeat(50) + "\n ", "descripcion")))
                .expectNext(new Technology(null, "a".repeat(50), "descripcion"))
                .verifyComplete();
        StepVerifier.create(useCase.register(new Technology(null, "  " + nombre + "  ", "descripcion")))
                .expectErrorSatisfies(ex -> assertEquals(TechnicalMessage.TECHNOLOGY_NAME_TOO_LONG,
                        ((BusinessException) ex).getTechnicalMessage()))
                .verify();
    }

    @Test
    void preservesInteriorSpacesAndCapitalization() {
        when(persistence.existsByName("Java  Script")).thenReturn(Mono.just(false));
        when(persistence.save(any())).thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        StepVerifier.create(useCase.register(new Technology(null, "  Java  Script  ", "descripcion")))
                .expectNext(new Technology(null, "Java  Script", "descripcion"))
                .verifyComplete();
    }

    @Test
    void rejectsExistingNameWithoutSaving() {
        when(persistence.existsByName("JAVA")).thenReturn(Mono.just(true));
        StepVerifier.create(useCase.register(new Technology(null, " JAVA ", "descripcion")))
                .expectErrorSatisfies(ex -> assertEquals(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS,
                        ((BusinessException) ex).getTechnicalMessage()))
                .verify();
        verify(persistence, never()).save(any());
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

    @Test
    void findsExistingTechnologyByPositiveId() {
        Technology technology = new Technology(1L, "Java", "Lenguaje");
        when(persistence.findById(1L)).thenReturn(Mono.just(technology));

        Mono<Technology> result = useCase.findById(1L);
        verifyNoInteractions(persistence);
        StepVerifier.create(result)
                .expectNext(technology)
                .verifyComplete();
        verify(persistence).findById(1L);
    }

    @Test
    void rejectsMissingTechnologyAndInvalidIds() {
        when(persistence.findById(99L)).thenReturn(Mono.empty());

        StepVerifier.create(useCase.findById(99L))
                .expectErrorSatisfies(ex -> assertEquals(TechnicalMessage.TECHNOLOGY_NOT_FOUND,
                        ((BusinessException) ex).getTechnicalMessage()))
                .verify();
        for (Long id : new Long[]{null, 0L, -1L}) {
            StepVerifier.create(useCase.findById(id))
                    .expectErrorSatisfies(ex -> assertEquals(TechnicalMessage.INVALID_TECHNOLOGY_ID,
                            ((BusinessException) ex).getTechnicalMessage()))
                    .verify();
        }
    }
}
