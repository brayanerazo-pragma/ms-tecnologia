package com.example.resilient_api.infrastructure.entrypoints.mapper;

import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.application.config.MapStructConfig;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyRequest;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface TechnologyMapper {
    @Mapping(target = "id", ignore = true)
    Technology toDomain(TechnologyRequest request);

    TechnologyResponse toResponse(Technology technology);
}
