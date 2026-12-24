package ru.raccoon.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Запрос на регистрацию новой буровой скважины")
public record BoreholeCreateRequest(

        @Schema(description = "Уникальный код или номер скважины", example = "WELL-SARATOV-01")
        @NotBlank(message = "Код скважины обязателен")
        @Size(max = 64, message = "Код скважины не должен превышать 64 символа")
        String boreholeCode,

        @Schema(description = "Название месторождения", example = "Степновское")
        @Size(max = 128, message = "Название месторождения не должно превышать 128 символов")
        String fieldName,

        @Schema(description = "Флаг активного бурения (по умолчанию true)", example = "true", defaultValue = "true")
        Boolean isActive
) {}