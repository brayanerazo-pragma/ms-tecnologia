package com.example.resilient_api.infrastructure.entrypoints.config;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.infrastructure.entrypoints.filter.RouteRoleRule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.util.Set;

@Configuration
public class RouteAuthorizationConfig {
    @Bean
    public RouteRoleRule technologyRegistrationRule() {
        return new RouteRoleRule(HttpMethod.POST, "/tecnologias", Set.of("ADMIN"),
                TechnicalMessage.ADMIN_ROLE_REQUIRED);
    }

    @Bean
    public RouteRoleRule technologyLookupRule() {
        return new RouteRoleRule(HttpMethod.GET, "/tecnologias/{id}", Set.of("ADMIN"),
                TechnicalMessage.ADMIN_ROLE_REQUIRED_FOR_LOOKUP);
    }
}
