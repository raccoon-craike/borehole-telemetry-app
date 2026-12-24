package ru.raccoon.mapper;

import org.junit.jupiter.api.Test;
import ru.raccoon.dto.response.DrillingTelemetryItemResponse;
import ru.raccoon.dto.response.BoreholeDepthDiffResponse;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.entity.DrillingTelemetryId;
import ru.raccoon.repository.projection.BoreholeDepthDiffProjection;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DrillingTelemetryMapperTest {

    private final DrillingTelemetryMapper mapper = new DrillingTelemetryMapper();

    @Test
    void toResponse_MapsProjectionCorrectlyAndHandlesNull() {
        assertThat(mapper.toResponse(null)).isNull();

        Instant now = Instant.parse("2026-12-22T08:30:00Z");
        BoreholeDepthDiffProjection projection = new TestProjection(
                5L,
                "BORE-05",
                now,
                new BigDecimal("2450.750"),
                new BigDecimal("0.250")
        );

        BoreholeDepthDiffResponse response = mapper.toResponse(projection);

        assertThat(response).isNotNull();
        assertThat(response.boreholeId()).isEqualTo(5L);
        assertThat(response.boreholeCode()).isEqualTo("BORE-05");
        assertThat(response.measuredAt()).isEqualTo(now);
        assertThat(response.currentDepth()).isEqualByComparingTo("2450.750");
        assertThat(response.depthDiff()).isEqualByComparingTo("0.250");
    }

    @Test
    void toResponseList_MapsAllElements() {
        var p1 = new TestProjection(1L, "B-1", Instant.now(), new BigDecimal("100.0"), new BigDecimal("0.1"));
        var p2 = new TestProjection(2L, "B-2", Instant.now(), new BigDecimal("200.0"), new BigDecimal("0.2"));

        List<BoreholeDepthDiffResponse> list = mapper.toResponseList(List.of(p1, p2));

        assertThat(list).hasSize(2);
        assertThat(list).extracting(BoreholeDepthDiffResponse::boreholeCode)
                .containsExactly("B-1", "B-2");
    }

    // Простая реализация интерфейса проекции для теста без лишних моков
    private record TestProjection(
            Long boreholeId,
            String boreholeCode,
            Instant measuredAt,
            BigDecimal currentDepth,
            BigDecimal depthDiff
    ) implements BoreholeDepthDiffProjection {
        @Override public Long getBoreholeId() { return boreholeId; }
        @Override public String getBoreholeCode() { return boreholeCode; }
        @Override public Instant getMeasuredAt() { return measuredAt; }
        @Override public BigDecimal getCurrentDepth() { return currentDepth; }
        @Override public BigDecimal getDepthDiff() { return depthDiff; }
    }

    @Test
    void toItemResponse_MapsEntityToResponseAndHandlesNull() {
        assertThat(mapper.toItemResponse(null)).isNull();

        OffsetDateTime ts = OffsetDateTime.now();
        DrillingTelemetry entity = new DrillingTelemetry();
        entity.setId(new DrillingTelemetryId(1L, ts));
        entity.setDepth(new BigDecimal("777.888"));

        DrillingTelemetryItemResponse response = mapper.toItemResponse(entity);

        assertThat(response).isNotNull();
        assertThat(response.measuredAt()).isEqualTo(ts);
        assertThat(response.depth()).isEqualByComparingTo("777.888");
    }
}
