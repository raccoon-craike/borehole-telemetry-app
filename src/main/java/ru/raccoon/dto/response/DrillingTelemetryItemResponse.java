package ru.raccoon.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Точка замера телеметрии")
public record DrillingTelemetryItemResponse(

        @Schema(description = "Время замера", example = "2026-12-22T18:05:12Z")
        OffsetDateTime measuredAt,

        @Schema(description = "Глубина забоя в метрах", example = "1482.750")
        BigDecimal depth
) {}
