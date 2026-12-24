package ru.raccoon.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

@Schema(description = "Результат расчета проходки (дельты глубины) между соседними замерами")
public record BoreholeDepthDiffResponse(

        @Schema(description = "Идентификатор скважины", example = "1")
        Long boreholeId,

        @Schema(description = "Код/номер скважины", example = "WELL-SARATOV-01")
        String boreholeCode,

        @Schema(description = "Время актуального замера (UTC)", example = "2026-12-22T18:05:12Z")
        Instant measuredAt,

        @Schema(description = "Текущая глубина забоя в метрах", example = "1482.750")
        BigDecimal currentDepth,

        @Schema(description = "Разница глубины с предыдущим замером в метрах", example = "0.150")
        BigDecimal depthDiff
) {}
