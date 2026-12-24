package ru.raccoon.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Запрос на создание скважины со стартовым пакетом телеметрии")
public record BoreholeWithDrillingTelemetryCreateRequest(

        @Schema(description = "Уникальный код или номер скважины", example = "WELL-SARATOV-02")
        @NotBlank(message = "Код скважины обязателен")
        @Size(max = 64, message = "Код скважины не должен превышать 64 символа")
        String boreholeCode,

        @Schema(description = "Название месторождения", example = "Соколовогорское")
        @Size(max = 128, message = "Название месторождения не должно превышать 128 символов")
        String fieldName,

        @Schema(description = "Флаг активного бурения", example = "true", defaultValue = "true")
        Boolean isActive,

        @Schema(description = "Список начальных посекундных замеров")
        @NotEmpty(message = "Список начальных замеров не может быть пустым")
        List<@Valid DrillingTelemetryInitialItemRequest> initialTelemetry
) {}
