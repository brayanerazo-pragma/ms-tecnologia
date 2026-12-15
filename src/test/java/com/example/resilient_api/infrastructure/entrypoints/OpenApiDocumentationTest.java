package com.example.resilient_api.infrastructure.entrypoints;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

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
}
