package com.example.resilient_api.infrastructure.entrypoints.mapper;

import com.example.resilient_api.application.config.MapStructConfig;
import com.example.resilient_api.domain.model.TechnologyBatch;
import com.example.resilient_api.domain.model.TechnologyDeletion;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyBatchRequest;
import com.example.resilient_api.infrastructure.entrypoints.dto.TechnologyDeletionResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.UUID;

@Mapper(config = MapStructConfig.class)
public interface TechnologyCoordinationMapper {
    TechnologyBatch toDomain(UUID operationId, TechnologyBatchRequest request);

    @Mapping(target = "pending", expression = "java(deletion.pending())")
    TechnologyDeletionResponse toResponse(TechnologyDeletion deletion);

    TechnologyDeletionResponse.Result toResponse(TechnologyDeletion.Result result);
}
