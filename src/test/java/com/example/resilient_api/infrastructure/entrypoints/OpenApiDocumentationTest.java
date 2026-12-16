package com.example.resilient_api.infrastructure.entrypoints;

import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.model.Technology;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.r2dbc.url=r2dbc:mysql://localhost:3306/technology_test",
        "spring.r2dbc.username=test",
        "spring.r2dbc.password=test",
        "spring.sql.init.mode=never"
})
@AutoConfigureWebTestClient
class OpenApiDocumentationTest {
    @Autowired
    private WebTestClient client;

    @MockBean
    private TechnologyPersistencePort persistence;

    @Test
    void documentsRegistrationContractWithoutRequiringRole() {
        client.get().uri("/v3/api-docs").exchange().expectStatus().isOk()
                .expectBody()
                .jsonPath("$.paths['/tecnologias'].post.operationId").isEqualTo("registrarTecnologia")
                .jsonPath("$.paths['/tecnologias'].post.parameters[0].name").isEqualTo("X-Role")
                .jsonPath("$.paths['/tecnologias'].post.parameters[0].required").isEqualTo(true)
                .jsonPath("$.paths['/tecnologias'].post.parameters[0].schema.enum[0]").isEqualTo("ADMIN")
                .jsonPath("$.paths['/tecnologias'].post.requestBody.required").isEqualTo(true)
                .jsonPath("$.paths['/tecnologias'].post.requestBody.content['application/json'].schema['$ref']")
                .isEqualTo("#/components/schemas/TechnologyRequest")
                .jsonPath("$.paths['/tecnologias'].post.responses['201'].content['application/json'].schema['$ref']")
                .isEqualTo("#/components/schemas/TechnologyResponse")
                .jsonPath("$.paths['/tecnologias'].post.responses['400']").exists()
                .jsonPath("$.paths['/tecnologias'].post.responses['403']").exists()
                .jsonPath("$.paths['/tecnologias'].post.responses['409']").exists()
                .jsonPath("$.paths['/tecnologias'].post.responses['500']").exists()
                .jsonPath("$.components.schemas.TechnologyRequest.required").isArray()
                .jsonPath("$.components.schemas.TechnologyRequest.properties.descripcion.maxLength").isEqualTo(90)
                .jsonPath("$.components.schemas.TechnologyResponse.properties.nombre.maxLength").isEqualTo(50);
    }

    @Test
    void servesSwaggerUiWithoutRequiringRole() {
        String location = client.get().uri("/swagger-ui.html").exchange()
                .expectStatus().is3xxRedirection().returnResult(Void.class)
                .getResponseHeaders().getFirst("Location");
        assertThat(location).isNotBlank();
        client.get().uri(location).exchange().expectStatus().isOk()
                .expectBody(String.class).value(body -> assertThat(body).contains("Swagger UI"));
    }

    @Test
    void documentsAndServesTechnologyLookup() {
        client.get().uri("/v3/api-docs").exchange().expectStatus().isOk()
                .expectBody()
                .jsonPath("$.paths['/tecnologias/{id}'].get.operationId").isEqualTo("obtenerTecnologiaPorId")
                .jsonPath("$.paths['/tecnologias/{id}'].get.parameters[0].name").isEqualTo("id")
                .jsonPath("$.paths['/tecnologias/{id}'].get.parameters[0].schema.minimum").isEqualTo(1)
                .jsonPath("$.paths['/tecnologias/{id}'].get.parameters[1].name").isEqualTo("X-Role")
                .jsonPath("$.paths['/tecnologias/{id}'].get.parameters[1].required").isEqualTo(true)
                .jsonPath("$.paths['/tecnologias/{id}'].get.parameters[1].schema.enum[0]").isEqualTo("ADMIN")
                .jsonPath("$.paths['/tecnologias/{id}'].get.responses['200']").exists()
                .jsonPath("$.paths['/tecnologias/{id}'].get.responses['400']").exists()
                .jsonPath("$.paths['/tecnologias/{id}'].get.responses['403']").exists()
                .jsonPath("$.paths['/tecnologias/{id}'].get.responses['404']").exists()
                .jsonPath("$.paths['/tecnologias/{id}'].get.responses['500']").exists();

        when(persistence.findById(1L)).thenReturn(Mono.just(new Technology(1L, "Java", "Lenguaje")));
        when(persistence.findById(2L)).thenReturn(Mono.empty());
        when(persistence.findById(3L)).thenReturn(Mono.error(new IllegalStateException("private detail")));
        client.get().uri("/tecnologias/1").header("X-Role", "ADMIN").exchange().expectStatus().isOk()
                .expectBody().json("{\"id\":1,\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}", true);
        client.get().uri("/tecnologias/2").header("X-Role", "ADMIN").exchange().expectStatus().isNotFound()
                .expectBody().json("{\"message\":\"Tecnologia no encontrada\"}", true);
        client.get().uri("/tecnologias/abc").header("X-Role", "ADMIN").exchange().expectStatus().isBadRequest()
                .expectBody().json("{\"message\":\"El id debe ser un numero entero positivo\"}", true);
        client.get().uri("/tecnologias/3").header("X-Role", "ADMIN").exchange().expectStatus().is5xxServerError()
                .expectBody().json("{\"message\":\"Something went wrong, please try again\"}", true);
        client.get().uri("/tecnologias/1").exchange().expectStatus().isForbidden()
                .expectBody().json("{\"message\":\"Se requiere el rol ADMIN para consultar tecnologias\"}", true);
    }

    @Test
    void handlesErrorsGloballyInApplicationContext() {
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\"}").exchange().expectStatus().isBadRequest()
                .expectBody().json("{\"message\":\"La descripcion es obligatoria\"}", true);

        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{invalid").exchange().expectStatus().isBadRequest()
                .expectBody().json("{\"message\":\"El cuerpo de la solicitud no es valido\"}", true);

        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.TEXT_PLAIN)
                .bodyValue("not json").exchange().expectStatus().isEqualTo(415)
                .expectBody().json("{\"message\":\"Unsupported Media Type\"}", true);

        when(persistence.existsByName("Java"))
                .thenReturn(Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS)));
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().isEqualTo(409)
                .expectBody().json("{\"message\":\"Ya existe una tecnologia con ese nombre\"}", true);

        when(persistence.existsByName("Java")).thenReturn(Mono.error(new IllegalStateException("private detail")));
        client.post().uri("/tecnologias").header("X-Role", "ADMIN").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"nombre\":\"Java\",\"descripcion\":\"Lenguaje\"}")
                .exchange().expectStatus().is5xxServerError()
                .expectBody().json("{\"message\":\"Something went wrong, please try again\"}", true);
    }
}
