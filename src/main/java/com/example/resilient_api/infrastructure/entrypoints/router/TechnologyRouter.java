package com.example.resilient_api.infrastructure.entrypoints.router;

import com.example.resilient_api.infrastructure.entrypoints.handler.TechnologyHandler;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyRequest;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springdoc.core.annotations.RouterOperation;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import static org.springframework.web.reactive.function.server.RequestPredicates.POST;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

@Configuration
public class TechnologyRouter {
    @Bean
    @RouterOperation(path = "/tecnologias", method = RequestMethod.POST,
            beanClass = TechnologyHandler.class, beanMethod = "register",
            operation = @Operation(operationId = "registrarTecnologia", tags = "Tecnologias",
                    summary = "Registrar una tecnologia",
                    description = "El nombre es unico sin distinguir mayusculas y distingue acentos. "
                            + "X-Role es un control por cabecera, no un mecanismo de autenticacion.",
                    parameters = @Parameter(name = "X-Role", in = ParameterIn.HEADER, required = true,
                            description = "Una unica cabecera con valor exacto ADMIN",
                            schema = @Schema(type = "string", allowableValues = "ADMIN", defaultValue = "ADMIN")),
                    requestBody = @RequestBody(required = true, content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = TechnologyRequest.class))),
                    responses = {
                            @ApiResponse(responseCode = "201", description = "Tecnologia registrada",
                                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(implementation = TechnologyResponse.class))),
                            @ApiResponse(responseCode = "400", description = "Solicitud invalida",
                                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(type = "object",
                                                    example = "{\"message\":\"La descripcion es obligatoria\"}"))),
                            @ApiResponse(responseCode = "403", description = "Cabecera de rol ausente, invalida o multiple",
                                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(type = "object",
                                                    example = "{\"message\":\"Se requiere el rol ADMIN para registrar tecnologias\"}"))),
                            @ApiResponse(responseCode = "409", description = "Nombre duplicado",
                                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(type = "object",
                                                    example = "{\"message\":\"Ya existe una tecnologia con ese nombre\"}")))
                    }))
    public RouterFunction<ServerResponse> technologyRoutes(TechnologyHandler handler) {
        return route(POST("/tecnologias"), handler::register);
    }
}
