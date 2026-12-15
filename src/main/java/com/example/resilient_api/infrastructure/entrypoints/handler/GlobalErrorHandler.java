package com.example.resilient_api.infrastructure.entrypoints.handler;

import com.example.resilient_api.infrastructure.entrypoints.handler.ErrorResponseTranslator.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;

@Slf4j
@Component
// Before WebFlux's status handler so client errors keep the JSON body.
@Order(-1)
public class GlobalErrorHandler implements ErrorWebExceptionHandler {
    private final ObjectMapper objectMapper;
    private final ErrorResponseTranslator translator;

    public GlobalErrorHandler(ObjectMapper objectMapper, ErrorResponseTranslator translator) {
        this.objectMapper = objectMapper;
        this.translator = translator;
    }

    @Override
    @NonNull
    public Mono<Void> handle(@NonNull ServerWebExchange exchange, @NonNull Throwable exception) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(exception);
        }

        ErrorResponse error = translator.translate(exception);
        if (error.status().is5xxServerError()) {
            log.error("Error al procesar la solicitud", exception);
        }

        exchange.getResponse().setStatusCode(error.status());
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return Mono.fromCallable(() -> objectMapper.writeValueAsBytes(Map.of("message", error.message())))
                .flatMap(bytes -> exchange.getResponse()
                        .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(bytes))));
    }
}
