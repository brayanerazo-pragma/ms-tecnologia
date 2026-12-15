package com.example.resilient_api.infrastructure.entrypoints.handler;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ErrorResponseTranslatorTest {
    private final ErrorResponseTranslator translator = new ErrorResponseTranslator();

    @Test
    void mapsBusinessErrorsByTechnicalMessage() {
        assertEquals(new ErrorResponseTranslator.ErrorResponse(HttpStatus.CONFLICT,
                        TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS.getMessage()),
                translator.translate(new BusinessException(TechnicalMessage.TECHNOLOGY_ALREADY_EXISTS)));
        assertEquals(new ErrorResponseTranslator.ErrorResponse(HttpStatus.BAD_REQUEST,
                        TechnicalMessage.TECHNOLOGY_NAME_REQUIRED.getMessage()),
                translator.translate(new BusinessException(TechnicalMessage.TECHNOLOGY_NAME_REQUIRED)));
        assertEquals(new ErrorResponseTranslator.ErrorResponse(HttpStatus.NOT_FOUND,
                        TechnicalMessage.TECHNOLOGY_NOT_FOUND.getMessage()),
                translator.translate(new BusinessException(TechnicalMessage.TECHNOLOGY_NOT_FOUND)));
    }

    @Test
    void handlesFrameworkErrorsWithoutExposingDetails() {
        assertEquals(new ErrorResponseTranslator.ErrorResponse(HttpStatus.BAD_REQUEST,
                        "El cuerpo de la solicitud no es valido"),
                translator.translate(new ServerWebInputException("private detail")));
        assertEquals(new ErrorResponseTranslator.ErrorResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "Unsupported Media Type"),
                translator.translate(new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "private detail")));
    }

    @Test
    void hidesUnexpectedAndServerErrors() {
        ErrorResponseTranslator.ErrorResponse expected = new ErrorResponseTranslator.ErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR, TechnicalMessage.INTERNAL_ERROR.getMessage());
        assertEquals(expected, translator.translate(new IllegalStateException("private detail")));
        assertEquals(expected, translator.translate(new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "private detail")));
    }
}
