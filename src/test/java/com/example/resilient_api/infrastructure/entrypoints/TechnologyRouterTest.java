package com.example.resilient_api.infrastructure.entrypoints;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.infrastructure.entrypoints.config.RouteAuthorizationConfig;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.domain.spi.TechnologyCoordinationPort;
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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TechnologyRouterTest {
    private final TechnologyPersistencePort persistence = mock(TechnologyPersistencePort.class);
    private final WebTestClient client = WebTestClient.bindToServer(new HttpHandlerConnector(
            WebHttpHandlerBuilder.webHandler(RouterFunctions.toWebHandler(
                            new TechnologyRouter().technologyRoutes(new TechnologyHandler(
                                    new TechnologyUseCase(persistence, mock(TechnologyCoordinationPort.class)),
                                    Mappers.getMapper(TechnologyMapper.class)))))
                    .filter(new RoleAuthorizationWebFilter(new ObjectMapper(),
                            java.util.List.of(new RouteAuthorizationConfig().technologyRegistrationRule(),
                                    new RouteAuthorizationConfig().technologyLookupRule())))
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
    void getsExistingTechnologyById() {
        when(persistence.findById(1L))
                .thenReturn(Mono.just(new Technology(1L, "Java", "Lenguaje de programación")));

        client.get().uri("/tecnologias/1").header("X-Role", "ADMIN").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.id").isEqualTo(1)
                .jsonPath("$.nombre").isEqualTo("Java")
                .jsonPath("$.descripcion").isEqualTo("Lenguaje de programación");
    }

    @Test
    void rejectsInvalidIdsBeforePersistence() {
        for (String id : new String[]{"abc", "0", "-1", "9223372036854775808"}) {
            client.get().uri("/tecnologias/{id}", id).header("X-Role", "ADMIN").exchange().expectStatus().isBadRequest()
                    .expectBody().jsonPath("$.message")
                    .isEqualTo(TechnicalMessage.INVALID_TECHNOLOGY_ID.getMessage());
        }
        verify(persistence, never()).findById(any());
    }

    @Test
    void doesNotTreatPersistenceNumberFormatErrorsAsInvalidIds() {
        when(persistence.findById(2L)).thenReturn(Mono.error(new NumberFormatException("internal")));

        client.get().uri("/tecnologias/2").header("X-Role", "ADMIN").exchange().expectStatus().is5xxServerError()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.INTERNAL_ERROR.getMessage());
    }

    @Test
    void returnsNotFoundAndHidesInternalErrors() {
        when(persistence.findById(99L)).thenReturn(Mono.empty());
        client.get().uri("/tecnologias/99").header("X-Role", "ADMIN").exchange().expectStatus().isNotFound()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.TECHNOLOGY_NOT_FOUND.getMessage());

        reset(persistence);
        when(persistence.findById(2L)).thenReturn(Mono.error(new RuntimeException("database password")));
        client.get().uri("/tecnologias/2").header("X-Role", "ADMIN").exchange().expectStatus().is5xxServerError()
                .expectBody().jsonPath("$.message").isEqualTo(TechnicalMessage.INTERNAL_ERROR.getMessage())
                .jsonPath("$").value(body -> assertFalse(body.toString().contains("database password")));
    }

    @Test
    void requiresAnUnambiguousAdminRoleForLookup() {
        client.get().uri("/tecnologias/1").exchange().expectStatus().isForbidden()
                .expectBody().jsonPath("$.message")
                .isEqualTo(TechnicalMessage.ADMIN_ROLE_REQUIRED_FOR_LOOKUP.getMessage());
        for (String role : new String[]{"", "PERSONA", "admin", "ADMIN,PERSONA"}) {
            client.get().uri("/tecnologias/1").header("X-Role", role)
                    .exchange().expectStatus().isForbidden();
        }
        client.get().uri("/tecnologias/1").header("X-Role", "ADMIN", "PERSONA")
                .exchange().expectStatus().isForbidden();
        client.get().uri("/tecnologias/1;ignored=value").exchange().expectStatus().isForbidden();
        client.get().uri(java.net.URI.create("/%74ecnologias/1")).exchange().expectStatus().isForbidden();
        verifyNoInteractions(persistence);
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
