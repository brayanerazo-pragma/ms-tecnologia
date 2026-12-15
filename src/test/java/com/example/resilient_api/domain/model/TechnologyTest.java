package com.example.resilient_api.domain.model;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.domain.exceptions.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TechnologyTest {
    @Test
    void normalizesNameAndPreservesDescription() {
        Technology technology = new Technology(12L, " \tJava  Script\n", " Lenguaje ");
        assertEquals("Java  Script", technology.nombre());
        assertEquals(" Lenguaje ", technology.descripcion());
        assertEquals(new Technology(null, "Java  Script", " Lenguaje "), technology.forRegistration());
    }

    @Test
    void acceptsMaximumUnicodeCodePointLengths() {
        Technology technology = new Technology(null, "😀".repeat(50), "😀".repeat(90));
        assertEquals(50, technology.nombre().codePointCount(0, technology.nombre().length()));
        assertEquals(90, technology.descripcion().codePointCount(0, technology.descripcion().length()));
    }

    @Test
    void rejectsInvalidFieldsAtConstruction() {
        assertInvalid(null, "descripcion", TechnicalMessage.TECHNOLOGY_NAME_REQUIRED);
        assertInvalid("   ", "descripcion", TechnicalMessage.TECHNOLOGY_NAME_REQUIRED);
        assertInvalid("😀".repeat(51), "descripcion", TechnicalMessage.TECHNOLOGY_NAME_TOO_LONG);
        assertInvalid("nombre", null, TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED);
        assertInvalid("nombre", "  ", TechnicalMessage.TECHNOLOGY_DESCRIPTION_REQUIRED);
        assertInvalid("nombre", "😀".repeat(91), TechnicalMessage.TECHNOLOGY_DESCRIPTION_TOO_LONG);
    }

    private void assertInvalid(String nombre, String descripcion, TechnicalMessage message) {
        BusinessException exception = assertThrows(BusinessException.class,
                () -> new Technology(null, nombre, descripcion));
        assertEquals(message, exception.getTechnicalMessage());
    }
}
