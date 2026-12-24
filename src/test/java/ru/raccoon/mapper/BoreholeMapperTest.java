package ru.raccoon.mapper;

import org.junit.jupiter.api.Test;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.request.DrillingTelemetryInitialItemRequest;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.dto.response.BoreholeWithDrillingTelemetryResponse;
import ru.raccoon.entity.Borehole;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.entity.DrillingTelemetryId;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BoreholeMapperTest {

    private final BoreholeMapper mapper = new BoreholeMapper();

    @Test
    void toEntity_FromCreateRequest_DefaultsIsActiveToTrueWhenNull() {
        var request = new BoreholeCreateRequest("WELL-10", "Ромашкинское", null);

        Borehole entity = mapper.toEntity(request);

        assertThat(entity.getBoreholeCode()).isEqualTo("WELL-10");
        assertThat(entity.getFieldName()).isEqualTo("Ромашкинское");
        assertThat(entity.getIsActive()).isTrue();
    }

    @Test
    void toEntity_FromWithDrillingTelemetryRequest_PreservesExplicitFalse() {
        var item = new DrillingTelemetryInitialItemRequest(OffsetDateTime.now(), new BigDecimal("500.000"));
        var request = new BoreholeWithDrillingTelemetryCreateRequest("WELL-20", "Приобское", false, List.of(item));

        Borehole entity = mapper.toEntity(request);

        assertThat(entity.getBoreholeCode()).isEqualTo("WELL-20");
        assertThat(entity.getFieldName()).isEqualTo("Приобское");
        assertThat(entity.getIsActive()).isFalse();
    }

    @Test
    void toResponse_MapsAllFieldsAndHandlesNull() {
        assertThat(mapper.toResponse(null)).isNull();

        OffsetDateTime createdAt = OffsetDateTime.of(2026, 12, 22, 12, 0, 0, 0, ZoneOffset.UTC);
        Borehole entity = new Borehole();
        entity.setBoreholeId(42L);
        entity.setBoreholeCode("WELL-42");
        entity.setFieldName("Самотлорское");
        entity.setIsActive(true);
        entity.setCreatedAt(createdAt);

        BoreholeResponse response = mapper.toResponse(entity);

        assertThat(response).isNotNull();
        assertThat(response.boreholeId()).isEqualTo(42L);
        assertThat(response.boreholeCode()).isEqualTo("WELL-42");
        assertThat(response.fieldName()).isEqualTo("Самотлорское");
        assertThat(response.isActive()).isTrue();
        assertThat(response.createdAt()).isEqualTo(createdAt);
    }

    @Test
    void toDrillingTelemetryRequests_AttachesBoreholeIdToEachItem() {
        OffsetDateTime t1 = OffsetDateTime.now();
        var items = List.of(
                new DrillingTelemetryInitialItemRequest(t1, new BigDecimal("120.500")),
                new DrillingTelemetryInitialItemRequest(t1.plusSeconds(1), new BigDecimal("121.000"))
        );

        List<DrillingTelemetryIngestRequest> result = mapper.toDrillingTelemetryRequests(77L, items);

        assertThat(result).hasSize(2);
        assertThat(result).allMatch(req -> req.boreholeId().equals(77L));
        assertThat(result.get(1).depth()).isEqualByComparingTo("121.000");
    }

    @Test
    void toWithDrillingTelemetryResponseList_GroupsTelemetryAndHandlesMissingEntries() {
        Borehole b1 = new Borehole();
        b1.setBoreholeId(1L);
        b1.setBoreholeCode("W-1");

        Borehole b2 = new Borehole();
        b2.setBoreholeId(2L);
        b2.setBoreholeCode("W-2");

        DrillingTelemetry t1 = new DrillingTelemetry();
        t1.setId(new DrillingTelemetryId(1L, OffsetDateTime.now()));
        t1.setDepth(new BigDecimal("999.123"));

        Map<Long, List<DrillingTelemetry>> telemetryMap = Map.of(1L, List.of(t1));

        List<BoreholeWithDrillingTelemetryResponse> responses =
                mapper.toWithDrillingTelemetryResponseList(List.of(b1, b2), telemetryMap);

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).telemetry()).hasSize(1);
        assertThat(responses.get(0).telemetry().getFirst().depth()).isEqualByComparingTo("999.123");
        // Для второй скважины замеров в карте нет — должен вернуться пустой список без NPE
        assertThat(responses.get(1).telemetry()).isEmpty();
    }
}
