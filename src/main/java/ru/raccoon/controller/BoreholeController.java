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
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.dto.response.BoreholeWithDrillingTelemetryResponse;
import ru.raccoon.service.BoreholeService;

import java.util.List;

@Tag(name = "Справочник скважин", description = "Управление буровыми скважинами и получение сводных данных с телеметрией")
@Validated
@RestController
@RequestMapping("/api/v1/boreholes")
@RequiredArgsConstructor
public class BoreholeController {

    private final BoreholeService boreholeService;

    @Operation(
            summary = "Получить список всех скважин",
            description = "Возвращает справочник всех скважин или только активных бурящихся скважин при передаче onlyActive=true."
    )
    @ApiResponse(responseCode = "200", description = "Список скважин успешно получен")
    @GetMapping
    public List<BoreholeResponse> getAllBoreholes(
            @Parameter(description = "Фильтр: возвращать только активные скважины", example = "true")
            @RequestParam(defaultValue = "false") boolean onlyActive
    ) {
        return boreholeService.getAllBoreholes(onlyActive);
    }

    @Operation(
            summary = "Получить одну скважину с последними замерами",
            description = "Возвращает карточку скважины и последние N замеров телеметрии (отсортированных от новых к старым)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Скважина и её телеметрия найдены"),
            @ApiResponse(responseCode = "400", description = "Некорректный лимит замеров"),
            @ApiResponse(responseCode = "404", description = "Скважина с указанным ID не найдена")
    })
    @GetMapping("/{boreholeId}/with-drilling-telemetry")
    public BoreholeWithDrillingTelemetryResponse getBoreholeWithDrillingTelemetry(
            @Parameter(description = "Идентификатор скважины", example = "1")
            @PathVariable Long boreholeId,
            @Parameter(description = "Максимальное количество последних замеров (от 1 до 5000)", example = "100")
            @RequestParam(defaultValue = "100") @Min(1) @Max(5000) int telemetryLimit
    ) {
        return boreholeService.getBoreholeWithDrillingTelemetry(boreholeId, telemetryLimit);
    }

    @Operation(
            summary = "Получить несколько скважин с последними замерами",
            description = "Загружает данные по списку ID скважин и последние N замеров для каждой за один SQL-запрос (LATERAL JOIN)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Данные по списку скважин успешно получены"),
            @ApiResponse(responseCode = "400", description = "Пустой список ID или некорректный лимит замеров")
    })
    @GetMapping("/with-drilling-telemetry")
    public List<BoreholeWithDrillingTelemetryResponse> getBoreholesWithDrillingTelemetry(
            @Parameter(description = "Список ID скважин через запятую", example = "1,2,3")
            @RequestParam @NotEmpty(message = "Список ID скважин не может быть пустым") List<Long> ids,
            @Parameter(description = "Максимальное количество последних замеров на каждую скважину", example = "100")
            @RequestParam(defaultValue = "100") @Min(1) @Max(5000) int telemetryLimit
    ) {
        return boreholeService.getBoreholesWithDrillingTelemetry(ids, telemetryLimit);
    }

    @Operation(
            summary = "Создать новую скважину",
            description = "Регистрирует новую буровую скважину без начальных замеров телеметрии."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Скважина успешно создана"),
            @ApiResponse(responseCode = "400", description = "Ошибка валидации полей запроса"),
            @ApiResponse(responseCode = "409", description = "Скважина с таким кодом уже существует")
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BoreholeResponse createBorehole(@RequestBody @Valid BoreholeCreateRequest request) {
        return boreholeService.createBorehole(request);
    }

    @Operation(
            summary = "Массовое создание скважин",
            description = "Создает несколько буровых скважин за одну транзакцию без начальных замеров."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Все скважины успешно созданы"),
            @ApiResponse(responseCode = "400", description = "Пустой список или ошибка валидации полей"),
            @ApiResponse(responseCode = "409", description = "Конфликт уникальности кода скважины")
    })
    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public List<BoreholeResponse> createBoreholesBatch(
            @RequestBody @NotEmpty List<@Valid BoreholeCreateRequest> requests
    ) {
        return boreholeService.createBoreholesBatch(requests);
    }

    @Operation(
            summary = "Создать скважину со стартовым пакетом замеров",
            description = "Атомарно создает скважину и загружает начальный пакет телеметрии в рамках одной транзакции."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Скважина и начальная телеметрия успешно сохранены"),
            @ApiResponse(responseCode = "400", description = "Ошибка валидации скважины или списка замеров"),
            @ApiResponse(responseCode = "409", description = "Скважина с таким кодом уже существует")
    })
    @PostMapping("/with-drilling-telemetry")
    @ResponseStatus(HttpStatus.CREATED)
    public BoreholeResponse createBoreholeWithDrillingTelemetry(
            @RequestBody @Valid BoreholeWithDrillingTelemetryCreateRequest request
    ) {
        return boreholeService.createBoreholeWithDrillingTelemetry(request);
    }
}
