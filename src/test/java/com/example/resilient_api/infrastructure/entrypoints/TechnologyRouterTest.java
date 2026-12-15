package com.example.resilient_api.infrastructure.entrypoints;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import com.example.resilient_api.domain.usecase.TechnologyUseCase;
import com.example.resilient_api.infrastructure.entrypoints.handler.TechnologyHandler;
import com.example.resilient_api.infrastructure.entrypoints.mapper.TechnologyMapper;
import com.example.resilient_api.infrastructure.entrypoints.router.TechnologyRouter;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TechnologyRouterTest {
    private final TechnologyPersistencePort persistence = mock(TechnologyPersistencePort.class);
    private final WebTestClient client = WebTestClient.bindToRouterFunction(
            new TechnologyRouter().technologyRoutes(new TechnologyHandler(new TechnologyUseCase(persistence),
                    Mappers.getMapper(TechnologyMapper.class))))
            .build();

    @Test
    void createsTechnology() {
        when(persistence.existsByName("Java")).thenReturn(Mono.just(false));
        when(persistence.save(any())).thenReturn(Mono.just(new Technology(1L, "Java", "Lenguaje")));
        client.post().uri("/tecnologias").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().isCreated()
                .expectBody().jsonPath("$.id").isEqualTo(1)
                .jsonPath("$.nombre").isEqualTo("Java")
                .jsonPath("$.descripcion").isEqualTo("Lenguaje");
    }

    @Test
    void rejectsInvalidAndEmptyRequests() {
        client.post().uri("/tecnologias").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\"}")
                .exchange().expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED.getMessage());
        client.post().uri("/tecnologias").contentType(MediaType.APPLICATION_JSON)
                .exchange().expectStatus().isBadRequest();
        client.post().uri("/tecnologias").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{invalid")
                .exchange().expectStatus().isBadRequest();
        verifyNoInteractions(persistence);
    }

    @Test
    void rejectsDuplicateName() {
        when(persistence.existsByName("Java")).thenReturn(Mono.just(false));
        when(persistence.save(any())).thenReturn(Mono.error(new BusinessException(
                new RuntimeException("duplicate"), TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS)));
        client.post().uri("/tecnologias").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS.getMessage());
    }
}
