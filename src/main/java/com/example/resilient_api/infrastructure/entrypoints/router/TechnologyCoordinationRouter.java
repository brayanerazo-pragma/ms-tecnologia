package com.example.resilient_api.infrastructure.entrypoints.router;

import com.example.resilient_api.infrastructure.entrypoints.handler.TechnologyCoordinationHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import static org.springframework.web.reactive.function.server.RouterFunctions.route;

@Configuration
public class TechnologyCoordinationRouter {
    @Bean
    public RouterFunction<ServerResponse> technologyCoordinationRoutes(TechnologyCoordinationHandler handler) {
        return route()
                .POST("/tecnologias/eliminaciones", handler::delete)
                .PUT("/tecnologias/referencias/{operationId}", handler::reserve)
                .PUT("/tecnologias/referencias/{operationId}/liberacion", handler::release)
                .build();
    }
}
