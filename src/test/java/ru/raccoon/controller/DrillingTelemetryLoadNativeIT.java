package ru.raccoon.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import ru.raccoon.AbstractNativeIntegrationTest;
import ru.raccoon.dto.request.*;
import ru.raccoon.dto.response.*;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class DrillingTelemetryLoadNativeIT extends AbstractNativeIntegrationTest {

    private static final Logger log = LoggerFactory.getLogger(DrillingTelemetryLoadNativeIT.class);

    private static final int BOREHOLE_COUNT = 500;
    private static final int SIMULATION_SECONDS = 10; // 10 сек * 500 скважин = 5 000 замеров

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private BoreholeRepository boreholeRepository;

    @Autowired
    private DrillingTelemetryRepository telemetryRepository;

    @BeforeEach
    void setUp() {
        telemetryRepository.deleteAllInBatch();
        boreholeRepository.deleteAllInBatch();
    }

    @Test
    void shouldHandle500TelemetryRecordsPerSecondAndCalculateDiffWithinSla() {
        // 1. Создаем 500 активных скважин одним пакетным запросом
        List<BoreholeCreateRequest> boreholeRequests = IntStream.rangeClosed(1, BOREHOLE_COUNT)
                .mapToObj(i -> new BoreholeCreateRequest(
                        String.format("LOAD-WELL-%04d", i),
                        "Месторождение Тест",
                        true
                ))
                .toList();

        ResponseEntity<List<BoreholeResponse>> createdResp = restTemplate.exchange(
                "/api/v1/boreholes/batch",
                HttpMethod.POST,
                new HttpEntity<>(boreholeRequests),
                new ParameterizedTypeReference<>() {}
        );

        assertThat(createdResp.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        List<BoreholeResponse> boreholes = createdResp.getBody();
        assertThat(boreholes).hasSize(BOREHOLE_COUNT);

        OffsetDateTime startTime = OffsetDateTime.of(2026, 12, 22, 12, 0, 0, 0, ZoneOffset.UTC);
        List<Long> batchDurationsMs = new ArrayList<>();

        // 2. Имитируем 10 секунд непрерывного потока: каждую секунду приходит 500 замеров
        for (int sec = 0; sec < SIMULATION_SECONDS; sec++) {
            final int currentSecond = sec;
            OffsetDateTime measuredAt = startTime.plusSeconds(currentSecond);

            // Каждую секунду глубина увеличивается ровно на 0.125 метра
            BigDecimal currentDepth = BigDecimal.valueOf(1000.000)
                    .add(BigDecimal.valueOf(0.125).multiply(BigDecimal.valueOf(currentSecond)));

            List<DrillingTelemetryIngestRequest> batch = boreholes.stream()
                    .map(b -> new DrillingTelemetryIngestRequest(b.boreholeId(), measuredAt, currentDepth))
                    .toList();

            Instant reqStart = Instant.now();
            ResponseEntity<Void> ingestResp = restTemplate.postForEntity(
                    "/api/v1/telemetry/batch",
                    batch,
                    Void.class
            );
            long elapsedMs = Duration.between(reqStart, Instant.now()).toMillis();
            batchDurationsMs.add(elapsedMs);

            assertThat(ingestResp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
            // Каждый батч из 500 записей должен сохраняться быстрее 1000 мс (иначе очередь начнет расти)
            assertThat(elapsedMs)
                    .as("Время вставки батча на %d-й секунде превысило 1 секунду", currentSecond)
                    .isLessThan(1000L);
        }

        double avgIngestMs = batchDurationsMs.stream().mapToLong(Long::longValue).average().orElse(0);
        log.info("=== РЕЗУЛЬТАТЫ НАГРУЗКИ (500 скважин x {} сек = {} записей) ===",
                SIMULATION_SECONDS, BOREHOLE_COUNT * SIMULATION_SECONDS);
        log.info("Среднее время HTTP POST /batch (500 записей): {} мс (макс: {} мс)",
                String.format("%.2f", avgIngestMs),
                batchDurationsMs.stream().mapToLong(Long::longValue).max().orElse(0));

        // 3. Проверяем скорость и точность аналитического запроса (LATERAL JOIN + LEAD по 500 скважинам)
        Instant queryStart = Instant.now();
        ResponseEntity<List<BoreholeDepthDiffResponse>> diffResp = restTemplate.exchange(
                "/api/v1/telemetry/depth-diff/latest",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {}
        );
        long queryElapsedMs = Duration.between(queryStart, Instant.now()).toMillis();
        log.info("Время выполнения GET /depth-diff/latest по 500 скважинам: {} мс", queryElapsedMs);

        assertThat(diffResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<BoreholeDepthDiffResponse> diffs = diffResp.getBody();
        assertThat(diffs).hasSize(BOREHOLE_COUNT);

        // Проверяем, что для каждой из 500 скважин дельта глубины посчитана точно (0.125 м)
        assertThat(diffs).allSatisfy(item ->
                assertThat(item.depthDiff()).isEqualByComparingTo("0.125")
        );
        // Чтение актуальной дельты по 500 скважинам должно укладываться в 500 мс
        assertThat(queryElapsedMs).isLessThan(500L);
    }

    @Test
    void shouldHandleConcurrentReadAndWriteLoadWithoutDeadlocksOrErrors() throws Exception {
        // 1. Подготавливаем 500 скважин и 2 стартовых замера на каждую (чтобы сразу считалась дельта)
        List<BoreholeCreateRequest> boreholeRequests = IntStream.rangeClosed(1, BOREHOLE_COUNT)
                .mapToObj(i -> new BoreholeCreateRequest("CONC-WELL-" + i, "Поле", true))
                .toList();

        List<BoreholeResponse> boreholes = restTemplate.exchange(
                "/api/v1/boreholes/batch",
                HttpMethod.POST,
                new HttpEntity<>(boreholeRequests),
                new ParameterizedTypeReference<List<BoreholeResponse>>() {}
        ).getBody();

        assertThat(boreholes).isNotNull();
        OffsetDateTime baseTime = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(20);

        for (int i = 0; i < 2; i++) {
            OffsetDateTime ts = baseTime.plusSeconds(i);
            BigDecimal depth = BigDecimal.valueOf(500 + i);
            List<DrillingTelemetryIngestRequest> initBatch = boreholes.stream()
                    .map(b -> new DrillingTelemetryIngestRequest(b.boreholeId(), ts, depth))
                    .toList();
            restTemplate.postForEntity("/api/v1/telemetry/batch", initBatch, Void.class);
        }

        // 2. Запускаем параллельную запись (5 батчей) и чтение (10 одновременных запросов дашборда)
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            List<CompletableFuture<Void>> futures = new ArrayList<>();

            // Поток записи
            futures.add(CompletableFuture.runAsync(() -> {
                for (int sec = 2; sec < 7; sec++) {
                    OffsetDateTime ts = baseTime.plusSeconds(sec);
                    BigDecimal depth = BigDecimal.valueOf(500 + sec);
                    List<DrillingTelemetryIngestRequest> batch = boreholes.stream()
                            .map(b -> new DrillingTelemetryIngestRequest(b.boreholeId(), ts, depth))
                            .toList();
                    ResponseEntity<Void> resp = restTemplate.postForEntity("/api/v1/telemetry/batch", batch, Void.class);
                    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
                }
            }, executor));

            // Параллельные читатели (имитация 10 открытых дашбордов операторов)
            for (int reader = 0; reader < 10; reader++) {
                futures.add(CompletableFuture.runAsync(() -> {
                    ResponseEntity<List<BoreholeDepthDiffResponse>> resp = restTemplate.exchange(
                            "/api/v1/telemetry/depth-diff/latest",
                            HttpMethod.GET,
                            null,
                            new ParameterizedTypeReference<>() {}
                    );
                    assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
                    assertThat(resp.getBody()).hasSize(BOREHOLE_COUNT);
                }, executor));
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        }
    }
}
