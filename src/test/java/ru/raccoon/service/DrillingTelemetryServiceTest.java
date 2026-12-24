package ru.raccoon.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import ru.raccoon.dto.response.BoreholeDepthDiffResponse;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.response.DrillingTelemetryItemResponse;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.entity.DrillingTelemetryId;
import ru.raccoon.exception.BoreholeNotFoundException;
import ru.raccoon.mapper.DrillingTelemetryMapper;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;
import ru.raccoon.repository.projection.BoreholeDepthDiffProjection;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DrillingTelemetryServiceTest {

    @Mock
    private DrillingTelemetryRepository drillingTelemetryRepository;

    @Mock
    private BoreholeRepository boreholeRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Spy
    private DrillingTelemetryMapper drillingTelemetryMapper = new DrillingTelemetryMapper();

    @InjectMocks
    private DrillingTelemetryService drillingTelemetryService;

    @Test
    void saveDrillingTelemetryBatch_EmptyOrNull_DoesNotCallJdbcTemplate() {
        drillingTelemetryService.saveDrillingTelemetryBatch(Collections.emptyList());
        drillingTelemetryService.saveDrillingTelemetryBatch(null);

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void saveDrillingTelemetryBatch_ValidBatch_CallsBatchUpdateAndBindsParameters() throws SQLException {
        OffsetDateTime measuredAt = OffsetDateTime.now();
        var item = new DrillingTelemetryIngestRequest(10L, measuredAt, new BigDecimal("1450.320"));
        var batch = List.of(item);

        drillingTelemetryService.saveDrillingTelemetryBatch(batch);

        ArgumentCaptor<ParameterizedPreparedStatementSetter<DrillingTelemetryIngestRequest>> setterCaptor =
                ArgumentCaptor.forClass(ParameterizedPreparedStatementSetter.class);

        verify(jdbcTemplate).batchUpdate(
                contains("INSERT INTO drilling_telemetry"),
                eq(batch),
                eq(500),
                setterCaptor.capture()
        );

        PreparedStatement ps = mock(PreparedStatement.class);
        setterCaptor.getValue().setValues(ps, item);

        verify(ps).setLong(1, 10L);
        verify(ps).setObject(2, measuredAt);
        verify(ps).setBigDecimal(3, new BigDecimal("1450.320"));
    }

    @Test
    void getLatestDepthDiffForActiveBoreholes_ReturnsMappedResponses() {
        BoreholeDepthDiffProjection proj = mock(BoreholeDepthDiffProjection.class);
        when(proj.getBoreholeId()).thenReturn(1L);
        when(proj.getBoreholeCode()).thenReturn("WELL-1");
        when(proj.getMeasuredAt()).thenReturn(Instant.now());
        when(proj.getCurrentDepth()).thenReturn(new BigDecimal("500.500"));
        when(proj.getDepthDiff()).thenReturn(new BigDecimal("0.150"));

        when(drillingTelemetryRepository.findLatestDepthDiffForAllActiveBoreholes()).thenReturn(List.of(proj));

        List<BoreholeDepthDiffResponse> result = drillingTelemetryService.getLatestDepthDiffForActiveBoreholes();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().boreholeCode()).isEqualTo("WELL-1");
        assertThat(result.getFirst().depthDiff()).isEqualByComparingTo("0.150");
    }

    @Test
    void getBoreholeDepthHistory_CalculatesCorrectFromTimeAndMapsResult() {
        OffsetDateTime beforeCall = OffsetDateTime.now().minusMinutes(30);
        when(drillingTelemetryRepository.findDepthDiffHistoryByBorehole(eq(5L), any(OffsetDateTime.class)))
                .thenReturn(List.of());

        List<BoreholeDepthDiffResponse> result = drillingTelemetryService.getBoreholeDepthHistory(5L, 30);

        assertThat(result).isEmpty();

        ArgumentCaptor<OffsetDateTime> timeCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(drillingTelemetryRepository).findDepthDiffHistoryByBorehole(eq(5L), timeCaptor.capture());

        OffsetDateTime afterCall = OffsetDateTime.now().minusMinutes(30);
        assertThat(timeCaptor.getValue()).isBetween(beforeCall.minusSeconds(1), afterCall.plusSeconds(1));
    }

    @Test
    void getAllDrillingTelemetryByBorehole_BoreholeExists_ReturnsMappedPage() {
        Long boreholeId = 7L;
        Pageable pageable = PageRequest.of(0, 10);
        OffsetDateTime ts = OffsetDateTime.now();

        DrillingTelemetry entity = new DrillingTelemetry();
        entity.setId(new DrillingTelemetryId(boreholeId, ts));
        entity.setDepth(new BigDecimal("1234.560"));

        when(boreholeRepository.existsById(boreholeId)).thenReturn(true);
        when(drillingTelemetryRepository.findAllByIdBoreholeIdOrderByIdMeasuredAtDesc(boreholeId, pageable))
                .thenReturn(new PageImpl<>(List.of(entity), pageable, 1));

        Page<DrillingTelemetryItemResponse> result =
                drillingTelemetryService.getAllDrillingTelemetryByBorehole(boreholeId, null, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().measuredAt()).isEqualTo(ts);
        assertThat(result.getContent().getFirst().depth()).isEqualByComparingTo("1234.560");
    }

    @Test
    void getAllDrillingTelemetryByBorehole_BoreholeNotFound_ThrowsException() {
        Long missingId = 999L;
        Pageable pageable = PageRequest.of(0, 10);

        when(boreholeRepository.existsById(missingId)).thenReturn(false);

        assertThatThrownBy(() -> drillingTelemetryService.getAllDrillingTelemetryByBorehole(missingId, null, null, pageable))
                .isInstanceOf(BoreholeNotFoundException.class)
                .hasMessageContaining("999");

        verifyNoInteractions(drillingTelemetryRepository);
    }

    @Test
    void getAllDrillingTelemetryByBorehole_WithFromAndTo_CallsBetweenQuery() {
        Long boreholeId = 7L;
        Pageable pageable = PageRequest.of(0, 10);
        OffsetDateTime from = OffsetDateTime.now().minusHours(2);
        OffsetDateTime to = OffsetDateTime.now().minusHours(1);

        when(boreholeRepository.existsById(boreholeId)).thenReturn(true);
        when(drillingTelemetryRepository.findAllByIdBoreholeIdAndIdMeasuredAtBetweenOrderByIdMeasuredAtDesc(
                boreholeId, from, to, pageable
        )).thenReturn(Page.empty(pageable));

        Page<DrillingTelemetryItemResponse> result =
                drillingTelemetryService.getAllDrillingTelemetryByBorehole(boreholeId, from, to, pageable);

        assertThat(result).isEmpty();
        verify(drillingTelemetryRepository)
                .findAllByIdBoreholeIdAndIdMeasuredAtBetweenOrderByIdMeasuredAtDesc(boreholeId, from, to, pageable);
    }

    @Test
    void getAllDrillingTelemetryByBorehole_FromAfterTo_ThrowsIllegalArgumentException() {
        OffsetDateTime from = OffsetDateTime.now();
        OffsetDateTime to = from.minusMinutes(5);
        Pageable pageable = PageRequest.of(0, 10);

        assertThatThrownBy(() ->
                drillingTelemetryService.getAllDrillingTelemetryByBorehole(1L, from, to, pageable)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'from'");

        verifyNoInteractions(boreholeRepository, drillingTelemetryRepository);
    }

    @Test
    void getAllDrillingTelemetryByBorehole_WithOnlyFrom_CallsGreaterThanEqualQuery() {
        Long boreholeId = 7L;
        Pageable pageable = PageRequest.of(0, 10);
        OffsetDateTime from = OffsetDateTime.now().minusHours(2);

        when(boreholeRepository.existsById(boreholeId)).thenReturn(true);
        when(drillingTelemetryRepository.findAllByIdBoreholeIdAndIdMeasuredAtGreaterThanEqualOrderByIdMeasuredAtDesc(
                boreholeId, from, pageable
        )).thenReturn(Page.empty(pageable));

        Page<DrillingTelemetryItemResponse> result =
                drillingTelemetryService.getAllDrillingTelemetryByBorehole(boreholeId, from, null, pageable);

        assertThat(result).isEmpty();
        verify(drillingTelemetryRepository)
                .findAllByIdBoreholeIdAndIdMeasuredAtGreaterThanEqualOrderByIdMeasuredAtDesc(boreholeId, from, pageable);
        verifyNoMoreInteractions(drillingTelemetryRepository);
    }

    @Test
    void getAllDrillingTelemetryByBorehole_WithOnlyTo_CallsLessThanEqualQuery() {
        Long boreholeId = 7L;
        Pageable pageable = PageRequest.of(0, 10);
        OffsetDateTime to = OffsetDateTime.now().minusHours(1);

        when(boreholeRepository.existsById(boreholeId)).thenReturn(true);
        when(drillingTelemetryRepository.findAllByIdBoreholeIdAndIdMeasuredAtLessThanEqualOrderByIdMeasuredAtDesc(
                boreholeId, to, pageable
        )).thenReturn(Page.empty(pageable));

        Page<DrillingTelemetryItemResponse> result =
                drillingTelemetryService.getAllDrillingTelemetryByBorehole(boreholeId, null, to, pageable);

        assertThat(result).isEmpty();
        verify(drillingTelemetryRepository)
                .findAllByIdBoreholeIdAndIdMeasuredAtLessThanEqualOrderByIdMeasuredAtDesc(boreholeId, to, pageable);
        verifyNoMoreInteractions(drillingTelemetryRepository);
    }
}
