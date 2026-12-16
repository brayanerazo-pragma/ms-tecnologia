package com.example.resilient_api.infrastructure.entrypoints.config;

import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyRequest;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyResponse;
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
import java.util.Map;

@Configuration
public class TechnologyOpenApiConfig {
    @Bean
    public OpenApiCustomizer technologyOpenApi() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            ModelConverters converters = ModelConverters.getInstance();
            converters.read(TechnologyRequest.class).forEach(openApi.getComponents()::addSchemas);
            converters.read(TechnologyResponse.class).forEach(openApi.getComponents()::addSchemas);
            openApi.path("/tecnologias", new PathItem().post(registerOperation()));
            openApi.path("/tecnologias/{id}",
                    new PathItem().get(findByIdOperation()));
        };
    }

    private Operation findByIdOperation() {
        return new Operation()
                .operationId("obtenerTecnologiaPorId")
                .tags(List.of("Tecnologias"))
                .summary("Obtener una tecnologia por ID")
                .description("X-Role es un control por cabecera, no un mecanismo de autenticacion.")
                .addParametersItem(new Parameter().name("id").in("path").required(true)
                        .description("Identificador numerico positivo")
                        .schema(new io.swagger.v3.oas.models.media.IntegerSchema()
                                .format("int64").minimum(java.math.BigDecimal.ONE)))
                .addParametersItem(new Parameter().name("X-Role").in("header").required(true)
                        .description("Una unica cabecera con valor exacto ADMIN")
                        .schema(new StringSchema()._enum(List.of("ADMIN"))._default("ADMIN")))
                .responses(new ApiResponses()
                        .addApiResponse("200", new ApiResponse().description("Tecnologia existente")
                                .content(json(new Schema<>().$ref("#/components/schemas/TechnologyResponse"))))
                        .addApiResponse("400", errorResponse("ID invalido",
                                "El id debe ser un numero entero positivo"))
                        .addApiResponse("403", errorResponse("Cabecera de rol ausente, invalida o multiple",
                                "Se requiere el rol ADMIN para consultar tecnologias"))
                        .addApiResponse("404", errorResponse("Tecnologia inexistente",
                                "Tecnologia no encontrada"))
                        .addApiResponse("500", errorResponse("Error interno",
                                "Something went wrong, please try again")));
    }

    private Operation registerOperation() {
        return new Operation()
                .operationId("registrarTecnologia")
                .tags(List.of("Tecnologias"))
                .summary("Registrar una tecnologia")
                .description("El nombre es unico sin distinguir mayusculas y distingue acentos. "
                        + "X-Role es un control por cabecera, no un mecanismo de autenticacion.")
                .addParametersItem(new Parameter().name("X-Role").in("header").required(true)
                        .description("Una unica cabecera con valor exacto ADMIN")
                        .schema(new StringSchema()._enum(List.of("ADMIN"))._default("ADMIN")))
                .requestBody(new RequestBody().required(true)
                        .content(json(new Schema<>().$ref("#/components/schemas/TechnologyRequest"))))
                .responses(new ApiResponses()
                        .addApiResponse("201", new ApiResponse().description("Tecnologia registrada")
                                .content(json(new Schema<>().$ref("#/components/schemas/TechnologyResponse"))))
                        .addApiResponse("400", errorResponse("Solicitud invalida",
                                "La descripcion es obligatoria"))
                        .addApiResponse("403", errorResponse("Cabecera de rol ausente, invalida o multiple",
                                "Se requiere el rol ADMIN para registrar tecnologias"))
                        .addApiResponse("409", errorResponse("Nombre duplicado",
                                "Ya existe una tecnologia con ese nombre"))
                        .addApiResponse("500", errorResponse("Error interno",
                                "Something went wrong, please try again")));
    }

    private ApiResponse errorResponse(String description, String message) {
        return new ApiResponse().description(description)
                .content(json(new ObjectSchema().addProperty("message", new StringSchema())
                        .example(Map.of("message", message))));
    }

    private Content json(Schema<?> schema) {
        return new Content().addMediaType(org.springframework.http.MediaType.APPLICATION_JSON_VALUE,
                new MediaType().schema(schema));
    }
}
