package com.example.resilient_api.infrastructure.entrypoints;

import com.example.resilient_api.domain.enums.TechnicalMessage;
import com.example.resilient_api.infrastructure.entrypoints.filter.RoleAuthorizationWebFilter;
import com.example.resilient_api.infrastructure.entrypoints.filter.RouteRoleRule;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoleAuthorizationWebFilterTest {
    private final RouteRoleRule readRule = new RouteRoleRule(HttpMethod.GET, "/capacidades/**",
            Set.of("ADMIN", "PERSONA"), TechnicalMessage.ADMIN_ROLE_REQUIRED);
    private final RouteRoleRule writeRule = new RouteRoleRule(HttpMethod.POST, "/capacidades",
            Set.of("ADMIN"), TechnicalMessage.ADMIN_ROLE_REQUIRED);
    private final RoleAuthorizationWebFilter filter = new RoleAuthorizationWebFilter(
            new ObjectMapper(), List.of(readRule, writeRule));

    @Test
    void acceptsAnyConfiguredRoleOnMatchingPathPattern() {
        for (String role : Set.of("ADMIN", "PERSONA")) {
            MockServerWebExchange exchange = MockServerWebExchange.from(
                    MockServerHttpRequest.get("/capacidades/1").header("X-Role", role));
            WebFilterChain chain = mock(WebFilterChain.class);
            when(chain.filter(exchange)).thenReturn(Mono.empty());
            StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
            verify(chain).filter(exchange);
        }
    }

    @Test
    void usesIndependentRulesForEachMethod() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/capacidades").header("X-Role", "PERSONA"));
        WebFilterChain chain = mock(WebFilterChain.class);
        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();
        assertEquals(403, exchange.getResponse().getStatusCode().value());
        verifyNoInteractions(chain);
    }

    @Test
    void doesNotBypassARestrictionWhenRulesOverlap() {
        RouteRoleRule stricterRule = new RouteRoleRule(HttpMethod.GET, "/capacidades/**",
                Set.of("ADMIN"), TechnicalMessage.ADMIN_ROLE_REQUIRED);
        RoleAuthorizationWebFilter overlapping = new RoleAuthorizationWebFilter(new ObjectMapper(),
                List.of(readRule, stricterRule));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/capacidades/1").header("X-Role", "PERSONA"));
        WebFilterChain chain = mock(WebFilterChain.class);
        StepVerifier.create(overlapping.filter(exchange, chain)).verifyComplete();
        assertEquals(403, exchange.getResponse().getStatusCode().value());
        verifyNoInteractions(chain);
    }

    @Test
    void rejectsInvalidRoleConfigurationAtStartup() {
        assertThrows(IllegalArgumentException.class, () -> new RouteRoleRule(HttpMethod.GET, "/capacidades",
                Set.of(), TechnicalMessage.ADMIN_ROLE_REQUIRED));
        assertThrows(IllegalArgumentException.class, () -> new RouteRoleRule(HttpMethod.GET, "/capacidades",
                Set.of("ADMIN,PERSONA"), TechnicalMessage.ADMIN_ROLE_REQUIRED));
    }
}
