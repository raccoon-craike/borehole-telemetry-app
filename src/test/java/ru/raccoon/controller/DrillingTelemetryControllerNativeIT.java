package ru.raccoon.controller;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import ru.raccoon.AbstractNativeIntegrationTest;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.request.DrillingTelemetryInitialItemRequest;
import ru.raccoon.dto.response.BoreholeDepthDiffResponse;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DrillingTelemetryControllerNativeIT extends AbstractNativeIntegrationTest {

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
    void shouldIngestBatchAndCalculateLatestDepthDiffCorrectly() {
        var createBorehole = new BoreholeCreateRequest("DRILL-77", "Северное", true);
        Long boreholeId = restTemplate.postForEntity(
                "/api/v1/boreholes",
                createBorehole,
                BoreholeResponse.class
        ).getBody().boreholeId();

        OffsetDateTime baseTime = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(10);
        var batch = List.of(
                new DrillingTelemetryIngestRequest(boreholeId, baseTime, new BigDecimal("100.000")),
                new DrillingTelemetryIngestRequest(boreholeId, baseTime.plusSeconds(1), new BigDecimal("100.250")),
                new DrillingTelemetryIngestRequest(boreholeId, baseTime.plusSeconds(2), new BigDecimal("100.600"))
        );

        ResponseEntity<Void> ingestResp = restTemplate.postForEntity(
                "/api/v1/telemetry/batch",
                batch,
                Void.class
        );
        assertThat(ingestResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);

        ResponseEntity<List<BoreholeDepthDiffResponse>> diffResp = restTemplate.exchange(
                "/api/v1/telemetry/depth-diff/latest",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {}
        );

        assertThat(diffResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(diffResp.getBody()).hasSize(1);

        BoreholeDepthDiffResponse result = diffResp.getBody().getFirst();
        assertThat(result.boreholeCode()).isEqualTo("DRILL-77");
        assertThat(result.currentDepth()).isEqualByComparingTo("100.600");
        assertThat(result.depthDiff()).isEqualByComparingTo("0.350");
    }

    @Test
    void shouldReturnPaginatedTelemetryForBoreholeOrderedByMeasuredAtDesc() {
        // 1. Создаем скважину с 3 начальными замерами
        OffsetDateTime t1 = OffsetDateTime.of(2026, 12, 22, 10, 0, 0, 0, ZoneOffset.UTC);
        var createReq = new BoreholeWithDrillingTelemetryCreateRequest(
                "PAGE-WELL-01",
                "Восточное",
                true,
                List.of(
                        new DrillingTelemetryInitialItemRequest(t1, new BigDecimal("200.000")),
                        new DrillingTelemetryInitialItemRequest(t1.plusSeconds(1), new BigDecimal("200.500")),
                        new DrillingTelemetryInitialItemRequest(t1.plusSeconds(2), new BigDecimal("201.000"))
                )
        );

        Long boreholeId = restTemplate.postForEntity(
                "/api/v1/boreholes/with-drilling-telemetry",
                createReq,
                BoreholeResponse.class
        ).getBody().boreholeId();

        // 2. Запрашиваем первую страницу размером 2 элемента (page=0&size=2)
        ResponseEntity<JsonNode> pageResp = restTemplate.getForEntity(
                "/api/v1/telemetry/boreholes/{boreholeId}?page=0&size=2",
                JsonNode.class,
                boreholeId
        );

        assertThat(pageResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = pageResp.getBody();
        assertThat(body).isNotNull();

        // Проверяем метаданные пагинации Spring Data Page
        assertThat(body.get("totalElements").asInt()).isEqualTo(3);
        assertThat(body.get("totalPages").asInt()).isEqualTo(2);

        // Проверяем сортировку от новых к старым: первым должен прийти замер 201.000, вторым — 200.500
        JsonNode content = body.get("content");
        assertThat(content).hasSize(2);
        assertThat(new BigDecimal(content.get(0).get("depth").asText())).isEqualByComparingTo("201.000");
        assertThat(new BigDecimal(content.get(1).get("depth").asText())).isEqualByComparingTo("200.500");
    }

    @Test
    void shouldReturn404WhenFetchingTelemetryForNonExistentBorehole() {
        ResponseEntity<ProblemDetail> resp = restTemplate.getForEntity(
                "/api/v1/telemetry/boreholes/999999?page=0&size=10",
                ProblemDetail.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getTitle()).isEqualTo("Ресурс не найден");
    }

    @Test
    void shouldReturn400BadRequestOnInvalidTelemetryPayload() {
        var invalidBatch = List.of(
                new DrillingTelemetryIngestRequest(null, null, new BigDecimal("-5.0"))
        );

        ResponseEntity<ProblemDetail> errorResp = restTemplate.postForEntity(
                "/api/v1/telemetry/batch",
                invalidBatch,
                ProblemDetail.class
        );

        assertThat(errorResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldFilterPaginatedTelemetryByDateRange() {
        OffsetDateTime t1 = OffsetDateTime.of(2026, 12, 22, 10, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime t2 = t1.plusSeconds(10);
        OffsetDateTime t3 = t1.plusSeconds(20);

        var createReq = new BoreholeWithDrillingTelemetryCreateRequest(
                "RANGE-WELL-01",
                "Месторождение",
                true,
                List.of(
                        new DrillingTelemetryInitialItemRequest(t1, new BigDecimal("100.000")),
                        new DrillingTelemetryInitialItemRequest(t2, new BigDecimal("105.000")),
                        new DrillingTelemetryInitialItemRequest(t3, new BigDecimal("110.000"))
                )
        );

        Long boreholeId = restTemplate.postForEntity(
                "/api/v1/boreholes/with-drilling-telemetry",
                createReq,
                BoreholeResponse.class
        ).getBody().boreholeId();

        // Запрашиваем только интервал [t1 + 5 сек, t1 + 15 сек] — должен вернуться только замер t2 (105.000)
        String url = String.format(
                "/api/v1/telemetry/boreholes/%d?from=%s&to=%s&page=0&size=10",
                boreholeId,
                t1.plusSeconds(5),
                t1.plusSeconds(15)
        );

        ResponseEntity<JsonNode> resp = restTemplate.getForEntity(url, JsonNode.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = resp.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("totalElements").asInt()).isEqualTo(1);
        assertThat(new BigDecimal(body.get("content").get(0).get("depth").asText()))
                .isEqualByComparingTo("105.000");
    }

    @Test
    void shouldReturn409ConflictWhenFromDateIsAfterToDate() {
        OffsetDateTime from = OffsetDateTime.of(2026, 12, 22, 12, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime to = from.minusMinutes(10);

        String url = String.format(
                "/api/v1/telemetry/boreholes/1?from=%s&to=%s",
                from,
                to
        );

        ResponseEntity<ProblemDetail> resp = restTemplate.getForEntity(url, ProblemDetail.class);

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getTitle()).isEqualTo("Конфликт данных");
    }

    @Test
    void shouldReturn400BadRequestWhenMinutesBackExceedsMax() {
        ResponseEntity<ProblemDetail> resp = restTemplate.getForEntity(
                "/api/v1/telemetry/boreholes/1/depth-diff?minutesBack=5000",
                ProblemDetail.class
        );

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getTitle()).isEqualTo("Некорректные параметры");
    }
}
