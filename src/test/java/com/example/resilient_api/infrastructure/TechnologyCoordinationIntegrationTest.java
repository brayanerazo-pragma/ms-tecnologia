package com.example.resilient_api.infrastructure;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion.Status;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.TechnologyCoordinationAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.ReactiveTransactionManager;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "TECHNOLOGY_MYSQL_INTEGRATION_TEST", matches = "true")
@SpringBootTest(properties = "technology-cleanup.enabled=true")
class TechnologyCoordinationIntegrationTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    @Autowired
    TechnologyCoordinationAdapter coordination;
    @Autowired
    DatabaseClient database;
    @Autowired
    ReactiveTransactionManager transactionManager;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.r2dbc.url", () -> required("TECHNOLOGY_TEST_DB_URL"));
        registry.add("spring.r2dbc.username", () -> required("TECHNOLOGY_TEST_DB_USERNAME"));
        registry.add("spring.r2dbc.password", () -> required("TECHNOLOGY_TEST_DB_PASSWORD"));
        registry.add("spring.sql.init.mode", () -> "always");
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing test configuration: " + name);
        }
        return value;
    }

    @Test
    void deletesExistingOrMissingIdsAndReplaysTerminalResults() {
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch batch = batch(id, Long.MAX_VALUE);
            return coordination.delete(batch)
                    .doOnNext(result -> assertThat(result.results()).allMatch(item -> item.status() == Status.ELIMINADA))
                    .flatMap(first -> coordination.delete(batch)
                            .doOnNext(repeated -> assertThat(repeated).isEqualTo(first)))
                    .then(exists(id));
        })).expectNext(false).expectComplete().verify(TIMEOUT);
    }

    @Test
    void preservesSharedTechnologiesUntilAllReservationsAreReleased() {
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch first = batch(id);
            TechnologyBatch second = batch(id);
            return coordination.reserve(first).then(coordination.reserve(second))
                    .then(coordination.delete(batch(id)))
                    .doOnNext(result -> assertThat(result.results().get(0).status()).isEqualTo(Status.CONSERVADA))
                    .then(coordination.release(first))
                    .then(coordination.delete(batch(id)))
                    .doOnNext(result -> assertThat(result.results().get(0).status()).isEqualTo(Status.CONSERVADA))
                    .then(coordination.release(second)).then(coordination.release(second))
                    .then(coordination.delete(batch(id))).then(exists(id));
        })).expectNext(false).expectComplete().verify(TIMEOUT);
    }

    @Test
    void releaseBeforeReservationPreventsLateOrRepeatedActivation() {
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch batch = batch(id);
            return coordination.release(batch).then(coordination.reserve(batch));
        })).expectErrorSatisfies(error -> assertBusiness(error, TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT))
                .verify(TIMEOUT);
    }

    @Test
    void rejectsPayloadAndOperationKindConflicts() {
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch batch = batch(id);
            return coordination.reserve(batch)
                    .then(coordination.reserve(new TechnologyBatch(batch.operationId(), List.of(id, Long.MAX_VALUE))));
        })).expectErrorSatisfies(error -> assertBusiness(error, TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT))
                .verify(TIMEOUT);
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch batch = batch(id);
            return coordination.reserve(batch).then(coordination.delete(batch));
        })).expectErrorSatisfies(error -> assertBusiness(error, TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT))
                .verify(TIMEOUT);
    }

    @Test
    void rollsBackAllReferencesWhenAnyTechnologyDoesNotExist() {
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch batch = batch(id, Long.MAX_VALUE);
            return coordination.reserve(batch)
                    .onErrorResume(BusinessException.class, error -> {
                        assertThat(error.getTechnicalMessage()).isEqualTo(TechnicalMessage.TECHNOLOGY_NOT_FOUND);
                        return Mono.empty();
                    })
                    .then(database.sql("SELECT COUNT(*) AS total FROM technology_references WHERE reservation_id = :id")
                            .bind("id", batch.operationId().toString())
                            .map((row, metadata) -> row.get("total", Long.class)).one());
        })).expectNext(0L).expectComplete().verify(TIMEOUT);
    }

    @Test
    void persistsPendingWorkWhileDeletionIsDisabledAndResumesWithTheSameKey() {
        TechnologyCoordinationAdapter disabled = new TechnologyCoordinationAdapter(database, transactionManager, false);
        StepVerifier.create(technology().flatMap(id -> {
            TechnologyBatch batch = batch(id);
            return disabled.delete(batch)
                    .doOnNext(result -> assertThat(result.pending()).isTrue())
                    .then(exists(id)).doOnNext(found -> assertThat(found).isTrue())
                    .then(persistedState(batch))
                    .doOnNext(state -> assertThat(state).isEqualTo("PENDING"))
                    .then(coordination.delete(batch))
                    .map(result -> result.results().get(0).status());
        })).expectNext(Status.ELIMINADA).expectComplete().verify(TIMEOUT);
    }

    @Test
    void rollsBackABatchFailureAndKeepsItsIntentRetryable() {
        String trigger = "fail_cleanup_" + UUID.randomUUID().toString().replace("-", "");
        StepVerifier.create(technology().flatMap(first -> technology().flatMap(second -> {
            TechnologyBatch batch = batch(first, second);
            return database.sql("CREATE TRIGGER " + trigger
                            + " BEFORE DELETE ON technologies FOR EACH ROW BEGIN IF OLD.id = " + second
                            + " THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'forced failure'; END IF; END")
                    .fetch().rowsUpdated()
                    .then(coordination.delete(batch))
                    .onErrorResume(BusinessException.class, error -> {
                        assertThat(error.getTechnicalMessage()).isEqualTo(TechnicalMessage.TECHNOLOGY_COORDINATION_UNAVAILABLE);
                        return Mono.empty();
                    })
                    .then(persistedState(batch))
                    .doOnNext(state -> assertThat(state).isEqualTo("PENDING"))
                    .then(Mono.zip(exists(first), exists(second)))
                    .doOnNext(found -> {
                        assertThat(found.getT1()).isTrue();
                        assertThat(found.getT2()).isTrue();
                    })
                    .then(database.sql("DROP TRIGGER " + trigger).fetch().rowsUpdated())
                    .then(coordination.delete(batch)).map(result -> result.pending());
        }))).expectNext(false).expectComplete().verify(TIMEOUT);
    }

    @Test
    void serializesNewReferencesAgainstDeletionAcrossAdapterInstances() {
        TechnologyCoordinationAdapter anotherReplica = new TechnologyCoordinationAdapter(database, transactionManager, true);
        StepVerifier.create(Flux.range(0, 20).concatMap(index -> technology().flatMap(id -> {
            TechnologyBatch reservation = batch(id);
            Mono<Boolean> reserve = anotherReplica.reserve(reservation).thenReturn(true)
                    .onErrorResume(BusinessException.class, error -> {
                        assertThat(error.getTechnicalMessage()).isEqualTo(TechnicalMessage.TECHNOLOGY_NOT_FOUND);
                        return Mono.just(false);
                    });
            return Mono.zip(reserve, coordination.delete(batch(id)))
                    .flatMap(outcome -> exists(id).doOnNext(found -> {
                        assertThat(found).isEqualTo(outcome.getT1());
                        assertThat(outcome.getT2().results().get(0).status())
                                .isEqualTo(found ? Status.CONSERVADA : Status.ELIMINADA);
                    }));
        })).then()).expectComplete().verify(TIMEOUT);
    }

    private Mono<Long> technology() {
        String name = "HU6B-" + UUID.randomUUID();
        return database.sql("INSERT INTO technologies (nombre, descripcion) VALUES (:name, 'HU6B test')")
                .bind("name", name).fetch().rowsUpdated()
                .then(database.sql("SELECT id FROM technologies WHERE nombre = :name").bind("name", name)
                        .map((row, metadata) -> row.get("id", Long.class)).one());
    }

    private Mono<Boolean> exists(Long id) {
        return database.sql("SELECT id FROM technologies WHERE id = :id").bind("id", id).fetch().one().hasElement();
    }

    private Mono<String> persistedState(TechnologyBatch batch) {
        return database.sql("SELECT state FROM technology_operations WHERE id = :id AND kind = 'DELETE'")
                .bind("id", batch.operationId().toString())
                .map((row, metadata) -> row.get("state", String.class)).one()
                .switchIfEmpty(Mono.error(new AssertionError("Expected persisted deletion operation")));
    }

    private TechnologyBatch batch(Long... ids) {
        return new TechnologyBatch(UUID.randomUUID(), List.of(ids));
    }

    private static void assertBusiness(Throwable error, TechnicalMessage message) {
        assertThat(error).isInstanceOfSatisfying(BusinessException.class,
                business -> assertThat(business.getTechnicalMessage()).isEqualTo(message));
    }
}
