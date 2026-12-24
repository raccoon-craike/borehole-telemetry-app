package ru.raccoon.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Сводная информация по скважине с последними замерами телеметрии")
public record BoreholeWithDrillingTelemetryResponse(

        @Schema(description = "Идентификатор скважины", example = "1")
        Long boreholeId,

        @Schema(description = "Код/номер скважины", example = "WELL-SARATOV-01")
        String boreholeCode,

        @Schema(description = "Название месторождения", example = "Степновское")
        String fieldName,

        @Schema(description = "Статус активности бурения", example = "true")
        Boolean isActive,

        @Schema(description = "Дата и время регистрации скважины", example = "2026-12-22T18:00:00Z")
        OffsetDateTime createdAt,

        @Schema(description = "Список последних замеров (от новых к старым)")
        List<DrillingTelemetryItemResponse> telemetry
) {}
