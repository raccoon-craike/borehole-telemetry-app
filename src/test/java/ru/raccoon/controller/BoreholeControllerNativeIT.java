package ru.raccoon.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import ru.raccoon.AbstractNativeIntegrationTest;
import ru.raccoon.dto.request.DrillingTelemetryInitialItemRequest;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.dto.response.BoreholeWithDrillingTelemetryResponse;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BoreholeControllerNativeIT extends AbstractNativeIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private BoreholeRepository boreholeRepository;

    @Autowired
    private DrillingTelemetryRepository telemetryRepository;

    @BeforeEach
    void cleanDb() {
        telemetryRepository.deleteAllInBatch();
        boreholeRepository.deleteAllInBatch();
    }

    @Test
    void shouldCreateBoreholeWithTelemetryAndFetchItBack() {
        OffsetDateTime t1 = OffsetDateTime.of(2026, 12, 22, 10, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime t2 = t1.plusSeconds(1);

        var request = new BoreholeWithDrillingTelemetryCreateRequest(
                "BORE-101",
                "Самотлорское",
                true,
                List.of(
                        new DrillingTelemetryInitialItemRequest(t1, new BigDecimal("1500.100")),
                        new DrillingTelemetryInitialItemRequest(t2, new BigDecimal("1500.450"))
                )
        );

        // 1. Создаем скважину с замерами
        ResponseEntity<BoreholeResponse> createResp = restTemplate.postForEntity(
                "/api/v1/boreholes/with-drilling-telemetry",
                request,
                BoreholeResponse.class
        );

        assertThat(createResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createResp.getBody()).isNotNull();
        Long createdId = createResp.getBody().boreholeId();

        // 2. Получаем скважину вместе с телеметрией (проверка LATERAL JOIN по массиву ID)
        ResponseEntity<BoreholeWithDrillingTelemetryResponse> getResp = restTemplate.getForEntity(
                "/api/v1/boreholes/{id}/with-drilling-telemetry?telemetryLimit=10",
                BoreholeWithDrillingTelemetryResponse.class,
                createdId
        );

        assertThat(getResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getResp.getBody()).isNotNull();
        assertThat(getResp.getBody().boreholeCode()).isEqualTo("BORE-101");
        assertThat(getResp.getBody().telemetry()).hasSize(2);
        // Самый свежий замер должен быть первым (ORDER BY measured_at DESC)
        assertThat(getResp.getBody().telemetry().getFirst().depth())
                .isEqualByComparingTo("1500.450");
    }

    @Test
    void shouldCreateBatchBoreholesAndFetchMultipleWithTelemetry() {
        var batchReq = List.of(
                new BoreholeCreateRequest("BORE-A", "Месторождение 1", true),
                new BoreholeCreateRequest("BORE-B", "Месторождение 2", true)
        );

        ResponseEntity<List<BoreholeResponse>> batchResp = restTemplate.exchange(
                "/api/v1/boreholes/batch",
                HttpMethod.POST,
                new HttpEntity<>(batchReq),
                new ParameterizedTypeReference<>() {}
        );

        assertThat(batchResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(batchResp.getBody()).hasSize(2);

        Long id1 = batchResp.getBody().get(0).boreholeId();
        Long id2 = batchResp.getBody().get(1).boreholeId();

        ResponseEntity<List<BoreholeWithDrillingTelemetryResponse>> multiResp = restTemplate.exchange(
                "/api/v1/boreholes/with-drilling-telemetry?ids={id1},{id2}",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {},
                id1, id2
        );

        assertThat(multiResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(multiResp.getBody()).hasSize(2);
    }

    @Test
    void shouldReturn409ConflictOnDuplicateCode() {
        var req = new BoreholeCreateRequest("DUP-01", "Поле", true);
        restTemplate.postForEntity("/api/v1/boreholes", req, BoreholeResponse.class);

        ResponseEntity<ProblemDetail> conflictResp = restTemplate.postForEntity(
                "/api/v1/boreholes",
                req,
                ProblemDetail.class
        );

        assertThat(conflictResp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflictResp.getBody()).isNotNull();
        assertThat(conflictResp.getBody().getTitle()).isEqualTo("Конфликт данных");
    }

    @Test
    void shouldReturn400BadRequestWhenCreatingBoreholeWithBlankCode() {
        var invalidReq = new BoreholeCreateRequest("   ", "Месторождение", true);

        ResponseEntity<ProblemDetail> resp = restTemplate.postForEntity(
                "/api/v1/boreholes",
                invalidReq,
                ProblemDetail.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getTitle()).isEqualTo("Некорректные данные");
    }

    @Test
    void shouldReturn400BadRequestWhenTelemetryLimitOutOfBounds() {
        ResponseEntity<ProblemDetail> resp = restTemplate.getForEntity(
                "/api/v1/boreholes/1/with-drilling-telemetry?telemetryLimit=0",
                ProblemDetail.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getTitle()).isEqualTo("Некорректные параметры");
    }

    @Test
    void shouldReturn404NotFoundWhenBoreholeDoesNotExist() {
        ResponseEntity<ProblemDetail> resp = restTemplate.getForEntity(
                "/api/v1/boreholes/999999/with-drilling-telemetry",
                ProblemDetail.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getTitle()).isEqualTo("Ресурс не найден");
    }
}
