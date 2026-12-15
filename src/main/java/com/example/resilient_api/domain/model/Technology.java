package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;

public record Technology(Long id, String nombre, String descripcion) {
    public Technology {
        if (nombre == null || nombre.isBlank()) {
            throw new BusinessException(TechnicalMessage.TECHNOLOGY_NAME_REQUIRED);
        }
        nombre = nombre.strip();
        if (nombre.codePointCount(0, nombre.length()) > 50) {
            throw new BusinessException(TechnicalMessage.TECHNOLOGY_NAME_TOO_LONG);
        }
        if (descripcion == null || descripcion.isBlank()) {
            throw new BusinessException(TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED);
        }
        if (descripcion.codePointCount(0, descripcion.length()) > 90) {
            throw new BusinessException(TechnicalMessage.TECHNOLOGY_DESCRIPTION_TOO_LONG);
        }
    }

    public Technology forRegistration() {
        return new Technology(null, nombre, descripcion);
    }
}
