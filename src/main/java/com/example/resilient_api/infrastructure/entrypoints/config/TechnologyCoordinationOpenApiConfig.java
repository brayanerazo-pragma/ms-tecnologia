package com.example.resilient_api.infrastructure.entrypoints.config;

import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyBatchRequest;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyDeletionResponse;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class TechnologyCoordinationOpenApiConfig {
    @Bean
    public OpenApiCustomizer technologyCoordinationOpenApi() {
        return api -> {
            if (api.getComponents() == null) {
                api.setComponents(new Components());
            }
            ModelConverters.getInstance().read(TechnologyBatchRequest.class).forEach(api.getComponents()::addSchemas);
            ModelConverters.getInstance().read(TechnologyDeletionResponse.class).forEach(api.getComponents()::addSchemas);
            api.path("/tecnologias/eliminaciones", new PathItem().post(
                    operation("eliminarTecnologiasSinReferencias", true)));
            Operation reserve = operation("reservarReferenciasTecnologias", false);
            reserve.getResponses().addApiResponse("404", error("Tecnologia a reservar inexistente"));
            api.path("/tecnologias/referencias/{operationId}", new PathItem().put(reserve));
            api.path("/tecnologias/referencias/{operationId}/liberacion", new PathItem().put(
                    operation("liberarReferenciasTecnologias", false)));
        };
    }

    private Operation operation(String id, boolean deletion) {
        String details = deletion
                ? "El borrado viene habilitado por defecto (TECHNOLOGY_CLEANUP_ENABLED=true): una tecnologia sin reservas se considera sin uso. Con false, los borrados quedan PENDIENTE. "
                    + "202 y PENDIENTE: reenvie el POST con la misma clave. "
                    + "200 contiene ELIMINADA (tambien si ya no existe) o CONSERVADA por referencias. "
                    + "Un resultado terminal no se reevalua: tras liberar referencias use una nueva operacion."
                : "La clave debe coincidir con operationId. La liberacion deja una marca durable: "
                    + "una reserva tardia no puede reactivarla. Reserve antes de guardar asociaciones; libere solo "
                    + "despues de confirmar su eliminacion local. No hay expiracion automatica.";
        Operation operation = new Operation().operationId(id).tags(List.of("Coordinacion de tecnologias"))
                .summary(id)
                .description("X-Role: ADMIN solo comprueba una cabecera; no autentica al consumidor. "
                        + "Lotes de 1 a 100 IDs enteros positivos, normalizados sin duplicados y ordenados. "
                        + "Idempotency-Key UUID canonico: reintentar con la misma clave y conjunto; otro contenido da 409. "
                        + details)
                .addParametersItem(new Parameter().name("X-Role").in("header").required(true)
                        .schema(new StringSchema()._enum(List.of("ADMIN"))._default("ADMIN")))
                .addParametersItem(new Parameter().name("Idempotency-Key").in("header").required(true)
                        .schema(new StringSchema().format("uuid")))
                .requestBody(new RequestBody().required(true)
                        .content(json(new Schema<>().$ref("#/components/schemas/TechnologyBatchRequest"))));
        if (!deletion) {
            operation.addParametersItem(new Parameter().name("operationId").in("path").required(true)
                    .schema(new StringSchema().format("uuid")));
        }
        ApiResponses responses = new ApiResponses();
        if (deletion) {
            for (String code : List.of("200", "202")) {
                responses.addApiResponse(code, new ApiResponse().description(code.equals("200") ? "Finalizada" : "Pendiente")
                        .content(json(new Schema<>().$ref("#/components/schemas/TechnologyDeletionResponse"))));
            }
        } else {
            responses.addApiResponse("204", new ApiResponse().description("Operacion confirmada; sin cuerpo"));
        }
        for (String code : List.of("400", "403", "409", "415", "500", "503")) {
            responses.addApiResponse(code, error(switch (code) {
                case "400" -> "UUID, cabeceras, cuerpo o IDs invalidos";
                case "403" -> "X-Role ausente, multiple o distinto de ADMIN";
                case "409" -> "Clave reutilizada con otros datos o reserva liberada";
                case "415" -> "Tipo de contenido no soportado";
                case "503" -> "Resultado no confirmado; reintentar con la misma clave";
                default -> "Error interno sin detalles sensibles";
            }));
        }
        return operation.responses(responses);
    }

    private ApiResponse error(String description) {
        return new ApiResponse().description(description)
                .content(json(new ObjectSchema().addProperty("message", new StringSchema())));
    }

    private Content json(Schema<?> schema) {
        return new Content().addMediaType("application/json", new MediaType().schema(schema));
    }
}
