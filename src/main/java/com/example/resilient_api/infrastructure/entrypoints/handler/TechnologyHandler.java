package com.example.resilient_api.infrastructure.entrypoints.handler;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyRequest;
import com.example.resilient_api.infrastructure.entrypoints.mapper.TechnologyMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

import java.util.Map;

@Slf4j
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
                .flatMap(saved -> ServerResponse.status(HttpStatus.CREATED).bodyValue(saved))
                .onErrorResume(BusinessException.class, ex -> error(
                        ex.getTechnicalMessage() == TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS
                                ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST,
                        ex.getTechnicalMessage().getMessage()))
                .onErrorResume(ServerWebInputException.class,
                        ex -> error(HttpStatus.BAD_REQUEST, "El cuerpo de la solicitud no es valido"))
                .doOnError(ex -> log.error("Error al registrar la tecnologia", ex));
    }

    public Mono<ServerResponse> findById(ServerRequest request) {
        return Mono.fromCallable(() -> Long.valueOf(request.pathVariable("id")))
                .onErrorMap(NumberFormatException.class,
                        ex -> new BusinessException(ex, TechnicalMessage.INVALID_TECHNOLOGY_ID))
                .flatMap(service::findById)
                .map(mapper::toResponse)
                .flatMap(found -> ServerResponse.ok().bodyValue(found))
                .onErrorResume(BusinessException.class, ex -> {
                    TechnicalMessage message = ex.getTechnicalMessage();
                    if (message == TechnicalMessage.TECHNOLOGY_NOT_FOUND) {
                        return error(HttpStatus.NOT_FOUND, message.getMessage());
                    }
                    if (message == TechnicalMessage.INVALID_TECHNOLOGY_ID) {
                        return error(HttpStatus.BAD_REQUEST, message.getMessage());
                    }
                    return error(HttpStatus.INTERNAL_SERVER_ERROR, TechnicalMessage.INTERNAL_ERROR.getMessage());
                })
                .onErrorResume(Exception.class, ex -> {
                    log.error("Error al consultar la tecnologia", ex);
                    return error(HttpStatus.INTERNAL_SERVER_ERROR, TechnicalMessage.INTERNAL_ERROR.getMessage());
                });
    }

    private Mono<ServerResponse> error(HttpStatus status, String message) {
        return ServerResponse.status(status).bodyValue(Map.of("message", message));
    }
}
