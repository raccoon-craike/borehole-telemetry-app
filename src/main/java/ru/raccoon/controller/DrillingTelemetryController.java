package ru.raccoon.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.raccoon.dto.response.DrillingTelemetryItemResponse;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.response.BoreholeDepthDiffResponse;
import ru.raccoon.service.DrillingTelemetryService;

import java.time.OffsetDateTime;
import java.util.List;

@Tag(name = "Телеметрия бурения", description = "Высокоскоростной прием замеров и аналитика изменения глубины забоя")
@Validated
@RestController
@RequestMapping("/api/v1/telemetry")
@RequiredArgsConstructor
public class DrillingTelemetryController {

    private final DrillingTelemetryService telemetryService;

    @Operation(
            summary = "Прием пачки замеров с буровой",
            description = "Выполняет пакетную вставку (batch insert) через JdbcTemplate. Оптимизировано под поток 500+ записей/сек. Дубликаты по (borehole_id, measured_at) игнорируются."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Пакет замеров принят и сохранен"),
            @ApiResponse(responseCode = "400", description = "Пустой пакет или некорректные значения замеров")
    })
    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void ingestBatch(@RequestBody @NotEmpty List<@Valid DrillingTelemetryIngestRequest> batch) {
        telemetryService.saveDrillingTelemetryBatch(batch);
    }

    @Operation(
            summary = "Получить текущую дельту глубины по всем активным скважинам",
            description = "Возвращает разницу между последним и предпоследним замером для каждой активной скважины с использованием покрывающего индекса."
    )
    @ApiResponse(responseCode = "200", description = "Актуальные данные по проходке успешно рассчитаны")
    @GetMapping("/depth-diff/latest")
    public List<BoreholeDepthDiffResponse> getLatestDepthDiffs() {
        return telemetryService.getLatestDepthDiffForActiveBoreholes();
    }

    @Operation(
            summary = "Получить историю изменения глубины по одной скважине",
            description = "Возвращает посекундную историю проходки (дельту глубины на каждом шаге) за последние N минут."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "История изменений глубины получена"),
            @ApiResponse(responseCode = "400", description = "Параметр minutesBack выходит за пределы 1..1440")
    })
    @GetMapping("/boreholes/{boreholeId}/depth-diff")
    public List<BoreholeDepthDiffResponse> getBoreholeHistory(
            @Parameter(description = "Идентификатор скважины", example = "1")
            @PathVariable Long boreholeId,
            @Parameter(description = "Глубина выборки в минутах (от 1 до 1440)", example = "60")
            @RequestParam(defaultValue = "60") @Min(1) @Max(1440) int minutesBack
    ) {
        return telemetryService.getBoreholeDepthHistory(boreholeId, minutesBack);
    }

    @Operation(
            summary = "Получить всю телеметрию по скважине с пагинацией и фильтром по датам",
            description = "Возвращает постраничный список замеров (от новых к старым). Поддерживает опциональную фильтрацию по границам времени from и to в формате ISO-8601."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Страница телеметрии успешно получена"),
            @ApiResponse(responseCode = "404", description = "Скважина с указанным ID не найдена"),
            @ApiResponse(responseCode = "409", description = "Некорректный диапазон дат (from позже to)")
    })
    @GetMapping("/boreholes/{boreholeId}")
    public Page<DrillingTelemetryItemResponse> getAllTelemetryByBorehole(
            @Parameter(description = "Идентификатор скважины", example = "1")
            @PathVariable Long boreholeId,
            @Parameter(description = "Начало периода (ISO-8601)", example = "2026-12-22T10:00:00Z")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @Parameter(description = "Конец периода (ISO-8601)", example = "2026-12-22T11:00:00Z")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @ParameterObject @PageableDefault(size = 500) Pageable pageable
    ) {
        return telemetryService.getAllDrillingTelemetryByBorehole(boreholeId, from, to, pageable);
    }
}
