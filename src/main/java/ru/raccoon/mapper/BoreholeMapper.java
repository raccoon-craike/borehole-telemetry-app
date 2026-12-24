package ru.raccoon.mapper;

import org.springframework.stereotype.Component;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.request.DrillingTelemetryInitialItemRequest;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.dto.response.BoreholeWithDrillingTelemetryResponse;
import ru.raccoon.dto.response.DrillingTelemetryItemResponse;
import ru.raccoon.entity.Borehole;
import ru.raccoon.entity.DrillingTelemetry;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Component
public class BoreholeMapper {

    public Borehole toEntity(BoreholeCreateRequest request) {
        Borehole borehole = new Borehole();
        borehole.setBoreholeCode(request.boreholeCode());
        borehole.setFieldName(request.fieldName());
        borehole.setIsActive(request.isActive() != null ? request.isActive() : true);
        return borehole;
    }

    public Borehole toEntity(BoreholeWithDrillingTelemetryCreateRequest request) {
        Borehole borehole = new Borehole();
        borehole.setBoreholeCode(request.boreholeCode());
        borehole.setFieldName(request.fieldName());
        borehole.setIsActive(request.isActive() != null ? request.isActive() : true);
        return borehole;
    }

    public BoreholeResponse toResponse(Borehole entity) {
        if (entity == null) {
            return null;
        }
        return new BoreholeResponse(
                entity.getBoreholeId(),
                entity.getBoreholeCode(),
                entity.getFieldName(),
                entity.getIsActive(),
                entity.getCreatedAt()
        );
    }

    public List<BoreholeResponse> toResponseList(List<Borehole> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public List<DrillingTelemetryIngestRequest> toDrillingTelemetryRequests(
            Long boreholeId,
            List<DrillingTelemetryInitialItemRequest> items
    ) {
        return items.stream()
                .map(item -> new DrillingTelemetryIngestRequest(boreholeId, item.measuredAt(), item.depth()))
                .toList();
    }

    public DrillingTelemetryItemResponse toDrillingTelemetryItemResponse(DrillingTelemetry entity) {
        return new DrillingTelemetryItemResponse(
                entity.getId().getMeasuredAt(),
                entity.getDepth()
        );
    }

    public BoreholeWithDrillingTelemetryResponse toWithDrillingTelemetryResponse(
            Borehole borehole,
            List<DrillingTelemetry> telemetryList
    ) {
        List<DrillingTelemetryItemResponse> items = telemetryList == null
                ? Collections.emptyList()
                : telemetryList.stream().map(this::toDrillingTelemetryItemResponse).toList();

        return new BoreholeWithDrillingTelemetryResponse(
                borehole.getBoreholeId(),
                borehole.getBoreholeCode(),
                borehole.getFieldName(),
                borehole.getIsActive(),
                borehole.getCreatedAt(),
                items
        );
    }

    public List<BoreholeWithDrillingTelemetryResponse> toWithDrillingTelemetryResponseList(
            List<Borehole> boreholes,
            Map<Long, List<DrillingTelemetry>> telemetryByBoreholeId
    ) {
        return boreholes.stream()
                .map(b -> toWithDrillingTelemetryResponse(
                        b,
                        telemetryByBoreholeId.getOrDefault(b.getBoreholeId(), Collections.emptyList())
                ))
                .toList();
    }
}