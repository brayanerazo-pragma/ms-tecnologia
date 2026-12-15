package com.example.resilient_api.infrastructure.entrypoints.handler;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyRequest;
import com.example.resilient_api.infrastructure.entrypoints.mapper.TechnologyMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

@Component
public class TechnologyHandler {
    private final TechnologyServicePort service;
    private final TechnologyMapper mapper;

    public TechnologyHandler(TechnologyServicePort service, TechnologyMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    public Mono<ServerResponse> register(ServerRequest request) {
        return request.bodyToMono(TechnologyRequest.class)
                .switchIfEmpty(Mono.error(new BusinessException(TechnicalMessage.TECHNOLOGY_BODY_REQUIRED)))
                .map(mapper::toDomain)
                .flatMap(service::register)
                .map(mapper::toResponse)
                .flatMap(saved -> ServerResponse.status(HttpStatus.CREATED).bodyValue(saved));
    }

    public Mono<ServerResponse> findById(ServerRequest request) {
        return Mono.fromCallable(() -> Long.valueOf(request.pathVariable("id")))
                .onErrorMap(NumberFormatException.class,
                        ex -> new BusinessException(ex, TechnicalMessage.INVALID_TECHNOLOGY_ID))
                .flatMap(service::findById)
                .map(mapper::toResponse)
                .flatMap(found -> ServerResponse.ok().bodyValue(found));
    }
}
