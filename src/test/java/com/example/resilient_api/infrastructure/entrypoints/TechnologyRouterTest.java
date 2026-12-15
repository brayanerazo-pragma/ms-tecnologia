package com.example.resilient_api.infrastructure.entrypoints;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.infrastructure.entrypoints.config.RouteAuthorizationConfig;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import com.example.resilient_api.domain.usecase.TechnologyUseCase;
import com.example.resilient_api.infrastructure.entrypoints.handler.TechnologyHandler;
import com.example.resilient_api.infrastructure.entrypoints.handler.GlobalErrorHandler;
import com.example.resilient_api.infrastructure.entrypoints.handler.ErrorResponseTranslator;
import com.example.resilient_api.infrastructure.entrypoints.mapper.TechnologyMapper;
import com.example.resilient_api.infrastructure.entrypoints.router.TechnologyRouter;
import com.example.resilient_api.infrastructure.entrypoints.filter.RoleAuthorizationWebFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.reactive.server.HttpHandlerConnector;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.server.adapter.WebHttpHandlerBuilder;
import reactor.core.publisher.Mono;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TechnologyRouterTest {
    private final TechnologyPersistencePort persistence = mock(TechnologyPersistencePort.class);
    private final WebTestClient client = WebTestClient.bindToServer(new HttpHandlerConnector(
            WebHttpHandlerBuilder.webHandler(RouterFunctions.toWebHandler(
                            new TechnologyRouter().technologyRoutes(new TechnologyHandler(new TechnologyUseCase(persistence),
                                    Mappers.getMapper(TechnologyMapper.class)))))
                    .filter(new RoleAuthorizationWebFilter(new ObjectMapper(),
                            java.util.List.of(new RouteAuthorizationConfig().technologyRegistrationRule())))
                    .exceptionHandler(new GlobalErrorHandler(new ObjectMapper(), new ErrorResponseTranslator()))
                    .build())).build();

    @Test
    void createsTechnology() {
        when(persistence.existsByName("Java")).thenReturn(Mono.just(false));
        when(persistence.save(any())).thenReturn(Mono.just(new Technology(1L, "Java", "Lenguaje")));
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().isCreated()
                .expectBody().jsonPath("$.id").isEqualTo(1)
                .jsonPath("$.nombre").isEqualTo("Java")
                .jsonPath("$.descripcion").isEqualTo("Lenguaje");
    }

    @Test
    void rejectsInvalidAndEmptyRequests() {
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\"}")
                .exchange().expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED.getMessage());
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .exchange().expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.TECHNOLOGY_BODY_REQUIRED.getMessage());
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{invalid")
                .exchange().expectStatus().isBadRequest()
                .expectBody().jsonPath("$.message").isEqualTo("El cuerpo de la solicitud no es valido");
        verifyNoInteractions(persistence);
    }

    @Test
    void rejectsDuplicateName() {
        when(persistence.existsByName("Java")).thenReturn(Mono.just(false));
        when(persistence.save(any())).thenReturn(Mono.error(new BusinessException(
                new RuntimeException("duplicate"), TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS)));
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS.getMessage());
    }

    @Test
    void rejectsMissingInvalidAndAmbiguousRolesBeforeAccessingPersistence() {
        client.post().uri("/tecnologias").exchange().expectStatus().isForbidden()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.ADMIN_ROLE_REQUIRED.getMessage());
        for (String role : new String[]{"", "PERSONA", "admin", "ADMIN,PERSONA"}) {
            client.post().uri("/tecnologias").header("X-Role", role)
                    .exchange().expectStatus().isForbidden();
        }
        client.post().uri("/tecnologias").header("X-Role", "ADMIN", "PERSONA")
                .exchange().expectStatus().isForbidden();
        client.post().uri("/tecnologias;ignored=value").exchange().expectStatus().isForbidden();
        client.post().uri(java.net.URI.create("/%74ecnologias")).exchange().expectStatus().isForbidden();
        verifyNoInteractions(persistence);
    }

    @Test
    void leavesOtherRequestsUnchanged() {
        client.get().uri("/actuator/health").exchange().expectStatus().isNotFound();
    }

    @Test
    void hidesUnexpectedErrors() {
        when(persistence.existsByName("Java"))
                .thenReturn(Mono.error(new IllegalStateException("sensitive database detail")));

        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().is5xxServerError()
                .expectBody().json("{\"message\":\"Something went wrong, please try again\"}", true);
    }

    @Test
    void preservesUnsupportedMediaType() {
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.TEXT_PLAIN)
                .bodyValue("not json")
                .exchange().expectStatus().isEqualTo(415);
        verifyNoInteractions(persistence);
    }
}
