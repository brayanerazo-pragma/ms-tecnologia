package com.example.resilient_api.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum TechnicalMessage {

    INTERNAL_ERROR("500","Something went wrong, please try again", ""),
    INTERNAL_ERROR_IN_ADAPTERS("PRC501","Something went wrong in adapters, please try again", ""),
    INVALID_REQUEST("400", "Bad Request, please verify data", ""),
    INVALID_PARAMETERS(INVALID_REQUEST.getCode(), "Bad Parameters, please verify data", ""),
    INVALID_EMAIL("403", "Invalid email, please verify", "email"),
    INVALID_MESSAGE_ID("404", "Invalid Message ID, please verify", "messageId"),
    UNSUPPORTED_OPERATION("501", "Method not supported, please try again", ""),
    USER_CREATED("201", "User created successfully", ""),
    ADAPTER_RESPONSE_NOT_FOUND("404-0", "invalid email, please verify", ""),
    USER_ALREADY_EXISTS("400","El usuario ya está registrado." ,"" ),
    TECHNOLOGY_BODY_REQUIRED("400", "El cuerpo es obligatorio", ""),
    TECHNOLOGY_NAME_REQUIRED("400", "El nombre es obligatorio", "nombre"),
    TECHNOLOGY_NAME_TOO_LONG("400", "El nombre no puede superar 50 caracteres", "nombre"),
    TECHNOLOGY_DESCRIPTION_REQUIRED("400", "La descripcion es obligatoria", "descripcion"),
    TECHNOLOGY_DESCRIPTION_TOO_LONG("400", "La descripcion no puede superar 90 caracteres", "descripcion"),
    TECHNOLOGY_ALREADY_EXISTS("409", "Ya existe una tecnologia con ese nombre", "nombre"),
    INVALID_TECHNOLOGY_ID("400", "El id debe ser un numero entero positivo", "id"),
    TECHNOLOGY_NOT_FOUND("404", "Tecnologia no encontrada", "id"),
    ADMIN_ROLE_REQUIRED("403", "Se requiere el rol ADMIN para registrar tecnologias", "X-Role"),
    ADMIN_ROLE_REQUIRED_FOR_LOOKUP("403", "Se requiere el rol ADMIN para consultar tecnologias", "X-Role"),
    INVALID_TECHNOLOGY_BATCH("400", "Se requiere UUID de operacion y entre 1 y 100 IDs enteros positivos", ""),
    TECHNOLOGY_OPERATION_CONFLICT("409", "Operacion reutilizada con otros datos o reserva ya liberada", ""),
    TECHNOLOGY_COORDINATION_UNAVAILABLE("503", "Operacion no confirmada; reintente con la misma clave", ""),
    ADMIN_ROLE_REQUIRED_FOR_COORDINATION("403", "Se requiere el rol ADMIN para coordinar tecnologias", "X-Role");

    private final String code;
    private final String message;
    private final String param;
}