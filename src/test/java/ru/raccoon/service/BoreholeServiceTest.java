package ru.raccoon.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.raccoon.dto.request.DrillingTelemetryInitialItemRequest;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.dto.response.BoreholeWithDrillingTelemetryResponse;
import ru.raccoon.entity.Borehole;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.entity.DrillingTelemetryId;
import ru.raccoon.exception.BoreholeNotFoundException;
import ru.raccoon.mapper.BoreholeMapper;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BoreholeServiceTest {

    @Mock
    private BoreholeRepository boreholeRepository;

    @Mock
    private DrillingTelemetryRepository drillingTelemetryRepository;

    @Mock
    private DrillingTelemetryService drillingTelemetryService;

    private BoreholeMapper boreholeMapper;
    
    private BoreholeService boreholeService;

    private Borehole sampleBorehole;

    @BeforeEach
    void setUp() {
        boreholeMapper = new BoreholeMapper();
        // Явный вызов конструктора исключает путаницу при AOT-компиляции и работе Mockito
        boreholeService = new BoreholeService(
                boreholeRepository,
                drillingTelemetryRepository,
                boreholeMapper,
                drillingTelemetryService
        );

        sampleBorehole = new Borehole();
        sampleBorehole.setBoreholeId(1L);
        sampleBorehole.setBoreholeCode("WELL-001");
        sampleBorehole.setFieldName("Приобское");
        sampleBorehole.setIsActive(true);
        sampleBorehole.setCreatedAt(OffsetDateTime.now());
    }

    @Test
    void createBorehole_Success() {
        var request = new BoreholeCreateRequest("WELL-001", "Приобское", true);
        when(boreholeRepository.findByBoreholeCode("WELL-001")).thenReturn(Optional.empty());
        when(boreholeRepository.save(any(Borehole.class))).thenReturn(sampleBorehole);

        BoreholeResponse response = boreholeService.createBorehole(request);

        assertThat(response.boreholeId()).isEqualTo(1L);
        assertThat(response.boreholeCode()).isEqualTo("WELL-001");
        verify(boreholeRepository).save(any(Borehole.class));
    }

    @Test
    void createBorehole_DuplicateCode_ThrowsException() {
        var request = new BoreholeCreateRequest("WELL-001", "Приобское", true);
        when(boreholeRepository.findByBoreholeCode("WELL-001")).thenReturn(Optional.of(sampleBorehole));

        assertThatThrownBy(() -> boreholeService.createBorehole(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("WELL-001");

        verify(boreholeRepository, never()).save(any());
    }

    @Test
    void createBoreholesBatch_Success() {
        var requests = List.of(
                new BoreholeCreateRequest("WELL-001", "Приобское", true),
                new BoreholeCreateRequest("WELL-002", "Самотлорское", false)
        );

        when(boreholeRepository.findByBoreholeCode(anyString())).thenReturn(Optional.empty());
        when(boreholeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<BoreholeResponse> responses = boreholeService.createBoreholesBatch(requests);

        assertThat(responses).hasSize(2);
        assertThat(responses).extracting(BoreholeResponse::boreholeCode)
                .containsExactly("WELL-001", "WELL-002");
        verify(boreholeRepository).saveAll(anyList());
    }

    @Test
    void createBoreholeWithDrillingTelemetry_Success() {
        var items = List.of(
                new DrillingTelemetryInitialItemRequest(OffsetDateTime.now().minusSeconds(1), new BigDecimal("100.500")),
                new DrillingTelemetryInitialItemRequest(OffsetDateTime.now(), new BigDecimal("100.850"))
        );
        var request = new BoreholeWithDrillingTelemetryCreateRequest("WELL-001", "Приобское", true, items);

        when(boreholeRepository.findByBoreholeCode("WELL-001")).thenReturn(Optional.empty());
        when(boreholeRepository.saveAndFlush(any(Borehole.class))).thenReturn(sampleBorehole);

        BoreholeResponse response = boreholeService.createBoreholeWithDrillingTelemetry(request);

        assertThat(response.boreholeId()).isEqualTo(1L);
        verify(drillingTelemetryService).saveDrillingTelemetryBatch(argThat(list -> list.size() == 2));
    }

    @Test
    void getBoreholeWithDrillingTelemetry_NotFound_ThrowsException() {
        when(boreholeRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> boreholeService.getBoreholeWithDrillingTelemetry(999L, 10))
                .isInstanceOf(BoreholeNotFoundException.class);
    }

    @Test
    void getBoreholesWithDrillingTelemetry_ReturnsGroupedTelemetry() {
        DrillingTelemetry telemetry = new DrillingTelemetry();
        telemetry.setId(new DrillingTelemetryId(1L, OffsetDateTime.now()));
        telemetry.setDepth(new BigDecimal("1500.000"));

        when(boreholeRepository.findAllById(List.of(1L))).thenReturn(List.of(sampleBorehole));
        when(drillingTelemetryRepository.findLatestTelemetryByBoreholeIds(new Long[]{1L}, 10))
                .thenReturn(List.of(telemetry));

        List<BoreholeWithDrillingTelemetryResponse> responses =
                boreholeService.getBoreholesWithDrillingTelemetry(List.of(1L), 10);

        assertThat(responses).hasSize(1);
        assertThat(responses.getFirst().telemetry()).hasSize(1);
    }
}
