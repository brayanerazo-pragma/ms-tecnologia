package com.example.resilient_api.infrastructure.entrypoints.handler;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import java.util.Map;

@Component
public class ErrorResponseTranslator {
    private static final Map<TechnicalMessage, HttpStatus> BUSINESS_STATUSES = Map.of(
            TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS, HttpStatus.CONFLICT,
            TechnicalMessage.TECHNOLOGY_NOT_FOUND, HttpStatus.NOT_FOUND,
            TechnicalMessage.TECHNOLOGY_OPERATION_CONFLICT, HttpStatus.CONFLICT,
            TechnicalMessage.TECHNOLOGY_COORDINATION_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE
    );

    public ErrorResponse translate(Throwable exception) {
        if (exception instanceof BusinessException businessException) {
            TechnicalMessage message = businessException.getTechnicalMessage();
            return new ErrorResponse(BUSINESS_STATUSES.getOrDefault(message, HttpStatus.BAD_REQUEST),
                    message.getMessage());
        }
        if (exception instanceof ServerWebInputException) {
            return new ErrorResponse(HttpStatus.BAD_REQUEST, "El cuerpo de la solicitud no es valido");
        }
        if (exception instanceof ResponseStatusException responseException
                && responseException.getStatusCode().is4xxClientError()) {
            HttpStatusCode status = responseException.getStatusCode();
            HttpStatus standardStatus = HttpStatus.resolve(status.value());
            return new ErrorResponse(status, standardStatus != null ? standardStatus.getReasonPhrase() : "Client error");
        }
        return new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, TechnicalMessage.INTERNAL_ERROR.getMessage());
    }

    public record ErrorResponse(HttpStatusCode status, String message) {
    }
}
