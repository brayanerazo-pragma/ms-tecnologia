package com.example.resilient_api.infrastructure.adapters.persistenceadapter.mapper;

import com.example.resilient_api.domain.model.Technology;
import com.example.resilient_api.infrastructure.adapters.persistenceadapter.entity.TechnologyEntity;
import com.example.resilient_api.application.config.MapStructConfig;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface TechnologyEntityMapper {
    @Mapping(target = "id", ignore = true)
    TechnologyEntity toNewEntity(Technology technology);

    Technology toDomain(TechnologyEntity entity);
}
