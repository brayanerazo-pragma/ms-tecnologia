package com.example.resilient_api.infrastructure.entrypoints.handler;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyBatchRequest;
import com.example.resilient_api.infrastructure.entrypoints.mapper.TechnologyCoordinationMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
public class TechnologyCoordinationHandler {
    private final TechnologyServicePort service;
    private final TechnologyCoordinationMapper mapper;

    public TechnologyCoordinationHandler(TechnologyServicePort service, TechnologyCoordinationMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    public Mono<ServerResponse> reserve(ServerRequest request) {
        return batch(request, true).flatMap(service::reserveReferences)
                .then(ServerResponse.noContent().build());
    }

    public Mono<ServerResponse> release(ServerRequest request) {
        return batch(request, true).flatMap(service::releaseReferences)
                .then(ServerResponse.noContent().build());
    }

    public Mono<ServerResponse> delete(ServerRequest request) {
        return batch(request, false).flatMap(service::deleteUnreferenced).flatMap(this::respond);
    }

    private Mono<ServerResponse> respond(TechnologyDeletion deletion) {
        return ServerResponse.status(deletion.pending() ? 202 : 200).bodyValue(mapper.toResponse(deletion));
    }

    private Mono<TechnologyBatch> batch(ServerRequest request, boolean matchesPath) {
        return Mono.fromCallable(() -> {
                    var values = request.headers().header("Idempotency-Key");
                    if (values.size() != 1) {
                        throw new BusinessException(TechnicalMessage.INVALID_TECHNOLOGY_BATCH);
                    }
                    UUID operationId = uuid(values.get(0));
                    if (matchesPath && !operationId.equals(uuid(request.pathVariable("operationId")))) {
                        throw new BusinessException(TechnicalMessage.INVALID_TECHNOLOGY_BATCH);
                    }
                    return operationId;
                })
                .flatMap(operationId -> request.bodyToMono(TechnologyBatchRequest.class)
                        .switchIfEmpty(Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_BODY_REQUIRED)))
                        .map(body -> mapper.toDomain(operationId, body)));
    }

    private UUID uuid(String value) {
        try {
            UUID id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException("UUID no canonico");
            }
            return id;
        } catch (IllegalArgumentException error) {
            throw new BusinessException(error, TechnicalMessage.INVALID_TECHNOLOGY_BATCH);
        }
    }
}
