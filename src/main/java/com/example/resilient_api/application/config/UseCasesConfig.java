package com.example.resilient_api.application.config;

import com.example.resilient_api.domain.api.TechnologyServicePort;
import com.example.resilient_api.domain.spi.TechnologyCoordinationPort;
import com.example.resilient_api.domain.spi.TechnologyPersistencePort;
import com.example.resilient_api.domain.usecase.TechnologyUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UseCasesConfig {
        @Bean
        public TechnologyServicePort technologyServicePort(TechnologyPersistencePort persistence,
                                                           TechnologyCoordinationPort coordination) {
                return new TechnologyUseCase(persistence, coordination);
        }
}
