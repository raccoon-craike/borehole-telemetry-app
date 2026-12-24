package ru.raccoon.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Единичный замер телеметрии с датчиков буровой")
public record DrillingTelemetryIngestRequest(

        @Schema(description = "Идентификатор скважины в БД", example = "1")
        @NotNull(message = "ID скважины обязателен")
        Long boreholeId,

        @Schema(description = "Дата и время снятия показаний (ISO-8601)", example = "2026-12-22T18:05:12Z")
        @NotNull(message = "Время замера обязательно")
        OffsetDateTime measuredAt,

        @Schema(description = "Текущая глубина забоя в метрах", example = "1482.750")
        @NotNull(message = "Глубина обязательна")
        @DecimalMin(value = "0.0", message = "Глубина не может быть отрицательной")
        BigDecimal depth
) {}
