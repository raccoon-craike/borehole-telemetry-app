package ru.raccoon.mapper;

import org.springframework.stereotype.Component;
import ru.raccoon.dto.response.DrillingTelemetryItemResponse;
import ru.raccoon.dto.response.BoreholeDepthDiffResponse;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.repository.projection.BoreholeDepthDiffProjection;

import java.util.List;

@Component
public class DrillingTelemetryMapper {

    public BoreholeDepthDiffResponse toResponse(BoreholeDepthDiffProjection projection) {
        if (projection == null) {
            return null;
        }
        return new BoreholeDepthDiffResponse(
                projection.getBoreholeId(),
                projection.getBoreholeCode(),
                projection.getMeasuredAt(),
                projection.getCurrentDepth(),
                projection.getDepthDiff()
        );
    }

    public List<BoreholeDepthDiffResponse> toResponseList(List<BoreholeDepthDiffProjection> projections) {
        return projections.stream()
                .map(this::toResponse)
                .toList();
    }

    public DrillingTelemetryItemResponse toItemResponse(DrillingTelemetry entity) {
        if (entity == null) {
            return null;
        }
        return new DrillingTelemetryItemResponse(
                entity.getId().getMeasuredAt(),
                entity.getDepth()
        );
    }
}