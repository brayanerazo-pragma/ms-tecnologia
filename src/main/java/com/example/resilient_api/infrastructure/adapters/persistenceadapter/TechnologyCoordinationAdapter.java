package com.example.resilient_api.infrastructure.adapters.persistenceadapter;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import com.example.resilient_api.domain.model.TechnologyDeletion.Result;
import com.example.resilient_api.domain.model.TechnologyDeletion.Status;
import com.example.resilient_api.domain.model.TechnologyOperation;
import com.example.resilient_api.domain.model.TechnologyOperation.Kind;
import com.example.resilient_api.domain.model.TechnologyOperation.State;
import com.example.resilient_api.domain.spi.TechnologyCoordinationPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.function.Supplier;

@Repository
public class TechnologyCoordinationAdapter implements TechnologyCoordinationPort {
    private final DatabaseClient database;
    private final TransactionalOperator transactions;
    private final boolean deletionEnabled;

    public TechnologyCoordinationAdapter(DatabaseClient database, ReactiveTransactionManager transactionManager,
                                         @Value("${technology-cleanup.enabled:false}") boolean deletionEnabled) {
        this.database = database;
        this.transactions = TransactionalOperator.create(transactionManager);
        this.deletionEnabled = deletionEnabled;
    }

    @Override
    public Mono<Void> reserve(TechnologyBatch batch) {
        return locked(() -> operation(batch, Kind.RESERVE)
                .map(TechnologyOperation::ensureReservable)
                .thenMany(Flux.fromIterable(batch.ids()))
                .concatMap(id -> reference(batch.operationId(), id))
                .then());
    }

    @Override
    public Mono<Void> release(TechnologyBatch batch) {
        return locked(() -> operation(batch, Kind.RESERVE)
                .then(database.sql("DELETE FROM technology_references WHERE reservation_id = :id")
                        .bind("id", batch.operationId().toString()).fetch().rowsUpdated())
                .then(markOperation(batch.operationId(), State.RELEASED)));
    }

    @Override
    public Mono<TechnologyDeletion> delete(TechnologyBatch batch) {
        // Persist intent separately so a rollback or a crash cannot look like successful deletion.
        return locked(() -> operation(batch, Kind.DELETE).then())
                .then(locked(() -> operation(batch, Kind.DELETE)
                        .filter(operation -> deletionEnabled && !operation.done())
                        .flatMap(operation -> Flux.fromIterable(batch.ids())
                                .concatMap(id -> deleteIfUnreferenced(batch.operationId(), id))
                                .then(markOperation(batch.operationId(), State.DONE)))))
                .then(readDeletionResult(batch));
    }

    private Mono<Void> reference(UUID operationId, Long technologyId) {
        return database.sql("SELECT id FROM technologies WHERE id = :id FOR UPDATE")
                .bind("id", technologyId).fetch().one()
                .switchIfEmpty(Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_NOT_FOUND)))
                .then(database.sql("""
                                INSERT INTO technology_references (reservation_id, technology_id)
                                VALUES (:operation, :technology)
                                ON DUPLICATE KEY UPDATE technology_id = technology_id
                                """)
                        .bind("operation", operationId.toString()).bind("technology", technologyId)
                        .fetch().rowsUpdated())
                .then();
    }

    private Mono<TechnologyDeletion> readDeletionResult(TechnologyBatch batch) {
        return findOperation(batch.operationId())
                .map(operation -> operation.confirm(batch, Kind.DELETE))
                .switchIfEmpty(Mono.error(
                        new BusinessException(TechnicalMessage.TECHNOLOGY_COORDINATION_UNAVAILABLE)))
                .flatMap(operation -> operation.done()
                        ? deletionResults(batch.operationId())
                        : Mono.just(TechnologyDeletion.inProgress(batch)))
                .onErrorMap(DataAccessException.class, this::unavailable);
    }

    private Mono<TechnologyDeletion> deletionResults(UUID operationId) {
        return database.sql("""
                        SELECT technology_id, outcome FROM technology_deletion_results
                        WHERE operation_id = :id ORDER BY technology_id
                        """)
                .bind("id", operationId.toString())
                .map((row, metadata) -> new Result(row.get("technology_id", Long.class),
                        Status.valueOf(row.get("outcome", String.class))))
                .all().collectList()
                .map(results -> new TechnologyDeletion(operationId, results));
    }

    private Mono<Void> deleteIfUnreferenced(UUID operationId, Long technologyId) {
        return database.sql("SELECT COUNT(*) AS total FROM technology_references WHERE technology_id = :id")
                .bind("id", technologyId)
                .map((row, metadata) -> Status.forReferences(row.get("total", Long.class))).one()
                .flatMap(outcome -> Mono.just(outcome)
                        .filter(Status::removesTechnology)
                        .flatMap(ignored -> database.sql("DELETE FROM technologies WHERE id = :id")
                                .bind("id", technologyId).fetch().rowsUpdated())
                        .then(database.sql("""
                                        INSERT INTO technology_deletion_results (operation_id, technology_id, outcome)
                                        VALUES (:operation, :technology, :outcome)
                                        """)
                                .bind("operation", operationId.toString()).bind("technology", technologyId)
                                .bind("outcome", outcome.name()).fetch().rowsUpdated()))
                .then();
    }

    private Mono<TechnologyOperation> operation(TechnologyBatch batch, Kind kind) {
        return database.sql("""
                        INSERT INTO technology_operations (id, kind, payload, state)
                        VALUES (:id, :kind, :payload, :state)
                        ON DUPLICATE KEY UPDATE id = id
                        """)
                .bind("id", batch.operationId().toString()).bind("kind", kind.name())
                .bind("payload", batch.payload()).bind("state", State.PENDING.name())
                .fetch().rowsUpdated()
                .then(findOperation(batch.operationId()))
                .map(operation -> operation.confirm(batch, kind));
    }

    private Mono<TechnologyOperation> findOperation(UUID operationId) {
        return database.sql("SELECT kind, payload, state FROM technology_operations WHERE id = :id")
                .bind("id", operationId.toString())
                .map((row, metadata) -> new TechnologyOperation(Kind.valueOf(row.get("kind", String.class)),
                        row.get("payload", String.class), State.valueOf(row.get("state", String.class))))
                .one();
    }

    private Mono<Void> markOperation(UUID operationId, State state) {
        return database.sql("UPDATE technology_operations SET state = :state WHERE id = :id")
                .bind("state", state.name()).bind("id", operationId.toString())
                .fetch().rowsUpdated().then();
    }

    private <T> Mono<T> locked(Supplier<Mono<T>> action) {
        // A shared InnoDB row fences every reservation, release and deletion across all replicas.
        return database.sql("SELECT id FROM technology_coordination WHERE id = 1 FOR UPDATE")
                .fetch().one()
                .switchIfEmpty(Mono.error(
                        new BusinessException(TechnicalMessage.TECHNOLOGY_COORDINATION_UNAVAILABLE)))
                .then(Mono.defer(action))
                .as(transactions::transactional)
                .onErrorMap(DataAccessException.class, this::unavailable);
    }

    private BusinessException unavailable(DataAccessException error) {
        return new BusinessException(error, TechnicalMessage.TECHNOLOGY_COORDINATION_UNAVAILABLE);
    }

}
