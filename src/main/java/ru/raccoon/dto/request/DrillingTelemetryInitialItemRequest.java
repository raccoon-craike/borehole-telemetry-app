package ru.raccoon.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Стартовый замер телеметрии при создании новой скважины")
public record DrillingTelemetryInitialItemRequest(

        @Schema(description = "Дата и время замера (ISO-8601)", example = "2026-12-22T18:00:00Z")
        @NotNull(message = "Время замера обязательно")
        OffsetDateTime measuredAt,

        @Schema(description = "Глубина забоя в метрах", example = "1250.450")
        @NotNull(message = "Глубина обязательна")
        @DecimalMin(value = "0.0", message = "Глубина не может быть отрицательной")
        BigDecimal depth
) {}