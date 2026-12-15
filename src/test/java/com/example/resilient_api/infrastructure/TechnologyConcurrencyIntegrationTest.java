package com.example.resilient_api.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "TECHNOLOGY_MYSQL_INTEGRATION_TEST", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TechnologyConcurrencyIntegrationTest {
    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.r2dbc.url", () -> required("TECHNOLOGY_TEST_DB_URL"));
        registry.add("spring.r2dbc.username", () -> required("TECHNOLOGY_TEST_DB_USERNAME"));
        registry.add("spring.r2dbc.password", () -> required("TECHNOLOGY_TEST_DB_PASSWORD"));
        registry.add("spring.sql.init.mode", () -> "always");
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required test environment variable: " + name);
        }
        return value;
    }

    @LocalServerPort
    int port;

    @Autowired
    DatabaseClient database;

    @Test
    void acceptsOnlyOneConcurrentRequestIgnoringCaseAndOuterSpaces() {
        WebClient client = WebClient.create("http://localhost:" + port);
        String nombre = "Java-" + UUID.randomUUID();
        List<Integer> statuses = Flux.range(0, 20)
                .flatMap(index -> client.post().uri("/tecnologias").header("X-Role", "ADMIN")
                        .bodyValue(Map.of("nombre", index % 2 == 0 ? "  " + nombre + "  " : nombre.toUpperCase(java.util.Locale.ROOT),
                                "descripcion", "Lenguaje"))
                        .exchangeToMono(response -> response.releaseBody().thenReturn(response.statusCode().value())), 20)
                .collectList()
                .block(Duration.ofSeconds(30));

        assertThat(statuses).hasSize(20).filteredOn(status -> status == 201).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(19);
        List<String> names = database.sql("SELECT nombre FROM technologies WHERE nombre = :nombre")
                .bind("nombre", nombre)
                .map((row, metadata) -> row.get("nombre", String.class))
                .all().collectList().block(Duration.ofSeconds(10));
        assertThat(names).hasSize(1).first().satisfies(name ->
                assertThat(name).isIn(nombre, nombre.toUpperCase(java.util.Locale.ROOT)));
    }
}
