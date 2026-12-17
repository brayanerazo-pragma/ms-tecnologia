package com.example.resilient_api.infrastructure.entrypoints;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import com.example.resilient_api.domain.spi.TechnologyCoordinationPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.r2dbc.url=r2dbc:mysql://localhost:3306/unused",
        "spring.r2dbc.username=test", "spring.r2dbc.password=test", "spring.sql.init.mode=never"
})
@AutoConfigureWebTestClient
class TechnologyCoordinationHttpTest {
    @Autowired
    WebTestClient client;
    @MockBean
    TechnologyCoordinationPort coordination;

    @Test
    void retriesPendingDeletionWithTheSameKeyAndIds() {
        UUID id = UUID.randomUUID();
        TechnologyBatch batch = new TechnologyBatch(id, List.of(1L));
        when(coordination.delete(batch))
                .thenReturn(Mono.just(new TechnologyDeletion(id, List.of(
                        new TechnologyDeletion.Result(1L, TechnologyDeletion.Status.PENDIENTE)))))
                .thenReturn(Mono.just(new TechnologyDeletion(id, List.of(
                        new TechnologyDeletion.Result(1L, TechnologyDeletion.Status.ELIMINADA)))));
        post(id, "{\"ids\":[1]}").expectStatus().isAccepted().expectBody()
                .jsonPath("$.operationId").isEqualTo(id.toString())
                .jsonPath("$.pending").isEqualTo(true)
                .jsonPath("$.results[0].status").isEqualTo("PENDIENTE");
        post(id, "{\"ids\":[1]}").expectStatus().isOk().expectBody()
                .jsonPath("$.operationId").isEqualTo(id.toString())
                .jsonPath("$.pending").isEqualTo(false)
                .jsonPath("$.results[0].status").isEqualTo("ELIMINADA");
    }

    @Test
    void keepsReservationAndReleaseRoutes() {
        UUID id = UUID.randomUUID();
        TechnologyBatch batch = new TechnologyBatch(id, List.of(1L));
        when(coordination.reserve(batch)).thenReturn(Mono.empty());
        when(coordination.release(batch)).thenReturn(Mono.empty());
        for (String suffix : List.of("", "/liberacion")) {
            client.put().uri("/tecnologias/referencias/" + id + suffix)
                    .header("X-Role", "ADMIN").header("Idempotency-Key", id.toString())
                    .bodyValue(Map.of("ids", List.of(1))).exchange().expectStatus().isNoContent();
        }
    }

    @Test
    void rejectsInvalidBatchesKeysAndMissingRolesInRealSpringContext() {
        UUID id = UUID.randomUUID();
        for (String body : List.of("{\"ids\":[1.1]}", "{\"ids\":[\"1\"]}", "{\"ids\":[null]}",
                "{\"ids\":[0]}", "{\"ids\":[]}", "{}", "{invalid")) {
            post(id, body).expectStatus().isBadRequest();
        }
        client.post().uri("/tecnologias/eliminaciones").header("X-Role", "ADMIN")
                .bodyValue(Map.of("ids", List.of(1))).exchange().expectStatus().isBadRequest();
        client.post().uri("/tecnologias/eliminaciones").header("Idempotency-Key", id.toString())
                .bodyValue(Map.of("ids", List.of(1))).exchange().expectStatus().isForbidden();
        client.put().uri("/tecnologias/referencias/" + id).exchange().expectStatus().isForbidden();
        client.put().uri("/tecnologias/referencias/" + id + "/liberacion").exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void translatesConflictsAndUncertainOutcomesWithoutLeakingDetails() {
        UUID id = UUID.randomUUID();
        when(coordination.delete(any())).thenReturn(Mono.error(
                new BusinessException(TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT)));
        post(id, "{\"ids\":[1]}").expectStatus().isEqualTo(409);
        when(coordination.delete(any())).thenReturn(Mono.error(
                new BusinessException(TechnicalMessage.TECHNOLOGY_COORDINATION_UNAVAILABLE)));
        post(id, "{\"ids\":[1]}").expectStatus().isEqualTo(503).expectBody()
                .jsonPath("$.message").isEqualTo("Operacion no confirmada; reintente con la misma clave");
        when(coordination.delete(any())).thenReturn(Mono.error(new IllegalStateException("private db password")));
        post(id, "{\"ids\":[1]}").expectStatus().is5xxServerError().expectBody()
                .jsonPath("$.message").isEqualTo("Something went wrong, please try again");
    }

    @Test
    void documentsTheCoordinationContract() {
        client.get().uri("/v3/api-docs").exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.paths['/tecnologias/eliminaciones'].post.responses['202']").exists()
                .jsonPath("$.paths['/tecnologias/eliminaciones'].post.responses['503']").exists()
                .jsonPath("$.paths['/tecnologias/referencias/{operationId}'].put.responses['204']").exists()
                .jsonPath("$.paths['/tecnologias/referencias/{operationId}/liberacion'].put").exists()
                .jsonPath("$.paths['/tecnologias/eliminaciones/{operationId}']").doesNotHaveJsonPath();
    }

    @Test
    void noLongerExposesADeletionStatusRoute() {
        client.get().uri("/tecnologias/eliminaciones/" + UUID.randomUUID())
                .exchange().expectStatus().isNotFound();
    }

    private WebTestClient.ResponseSpec post(UUID id, String json) {
        return client.post().uri("/tecnologias/eliminaciones").header("X-Role", "ADMIN")
                .header("Idempotency-Key", id.toString())
                .header("Content-Type", "application/json").bodyValue(json).exchange();
    }
}
