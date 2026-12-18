package com.example.resilient_api.infrastructure;

import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.entity.TechnologyEntity;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.mapper.TechnologyEntityMapper;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyRequest;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyResponse;
import com.example.resilient_api.infrastructure.entrypoints.mapper.TechnologyMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TechnologyMappersTest {
    private final TechnologyMapper httpMapper = Mappers.getMapper(TechnologyMapper.class);
    private final TechnologyEntityMapper entityMapper = Mappers.getMapper(TechnologyEntityMapper.class);

    @Test
    void mapsRequestAndResponse() {
        assertEquals(new Technology(null, "Java", "Lenguaje"),
                httpMapper.toDomain(new TechnologyRequest("Java", "Lenguaje")));
        assertEquals(new TechnologyResponse(5L, "Java", "Lenguaje"),
                httpMapper.toResponse(new Technology(5L, "Java", "Lenguaje")));
    }

    @Test
    void mapsNewEntityAndPersistedEntity() {
        assertEquals(new TechnologyEntity(null, "Java", "Lenguaje"),
                entityMapper.toNewEntity(new Technology(5L, "Java", "Lenguaje")));
        assertEquals(new Technology(5L, "Java", "Lenguaje"),
                entityMapper.toDomain(new TechnologyEntity(5L, "Java", "Lenguaje")));
    }
}
