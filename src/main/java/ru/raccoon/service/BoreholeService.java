package ru.raccoon.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.raccoon.dto.request.BoreholeCreateRequest;
import ru.raccoon.dto.response.BoreholeResponse;
import ru.raccoon.dto.request.BoreholeWithDrillingTelemetryCreateRequest;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.response.BoreholeWithDrillingTelemetryResponse;
import ru.raccoon.entity.Borehole;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.exception.BoreholeNotFoundException;
import ru.raccoon.mapper.BoreholeMapper;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BoreholeService {

    private final BoreholeRepository boreholeRepository;
    private final DrillingTelemetryRepository telemetryRepository;
    private final BoreholeMapper boreholeMapper;
    private final DrillingTelemetryService drillingTelemetryService;

    @Transactional(readOnly = true)
    public List<BoreholeResponse> getAllBoreholes(boolean onlyActive) {
        List<Borehole> boreholes = onlyActive
                ? boreholeRepository.findAllByIsActiveTrue()
                : boreholeRepository.findAll();
        return boreholeMapper.toResponseList(boreholes);
    }

    /**
     * Получить одну скважину вместе с последними N замерами телеметрии.
     */
    @Transactional(readOnly = true)
    public BoreholeWithDrillingTelemetryResponse getBoreholeWithDrillingTelemetry(
            Long boreholeId,
            int telemetryLimit
    ) {
        Borehole borehole = boreholeRepository.findById(boreholeId)
                .orElseThrow(() -> new BoreholeNotFoundException("Скважина с ID " + boreholeId + " не найдена"));

        List<DrillingTelemetry> telemetry = telemetryRepository.findLatestTelemetryByBoreholeIds(
                new Long[]{boreholeId},
                telemetryLimit
        );

        return boreholeMapper.toWithDrillingTelemetryResponse(borehole, telemetry);
    }

    /**
     * Получить список скважин по их ID вместе с последними N замерами для каждой.
     */
    @Transactional(readOnly = true)
    public List<BoreholeWithDrillingTelemetryResponse> getBoreholesWithDrillingTelemetry(
            List<Long> boreholeIds,
            int telemetryLimit
    ) {
        List<Borehole> boreholes = boreholeRepository.findAllById(boreholeIds);
        if (boreholes.isEmpty()) {
            return List.of();
        }

        Long[] foundIds = boreholes.stream()
                .map(Borehole::getBoreholeId)
                .toArray(Long[]::new);

        List<DrillingTelemetry> allTelemetry = telemetryRepository.findLatestTelemetryByBoreholeIds(
                foundIds,
                telemetryLimit
        );

        Map<Long, List<DrillingTelemetry>> groupedTelemetry = allTelemetry.stream()
                .collect(Collectors.groupingBy(t -> t.getId().getBoreholeId()));

        return boreholeMapper.toWithDrillingTelemetryResponseList(boreholes, groupedTelemetry);
    }

    @Transactional
    public BoreholeResponse createBorehole(BoreholeCreateRequest request) {
        validateUniqueCode(request.boreholeCode());
        Borehole saved = boreholeRepository.save(boreholeMapper.toEntity(request));
        return boreholeMapper.toResponse(saved);
    }

    @Transactional
    public List<BoreholeResponse> createBoreholesBatch(List<BoreholeCreateRequest> requests) {
        List<Borehole> entities = requests.stream()
                .peek(req -> validateUniqueCode(req.boreholeCode()))
                .map(boreholeMapper::toEntity)
                .toList();

        List<Borehole> savedAll = boreholeRepository.saveAll(entities);
        return boreholeMapper.toResponseList(savedAll);
    }

    @Transactional
    public BoreholeResponse createBoreholeWithDrillingTelemetry(
            BoreholeWithDrillingTelemetryCreateRequest request
    ) {
        validateUniqueCode(request.boreholeCode());
        Borehole savedBorehole = boreholeRepository.saveAndFlush(boreholeMapper.toEntity(request));

        List<DrillingTelemetryIngestRequest> telemetryBatch = boreholeMapper.toDrillingTelemetryRequests(
                savedBorehole.getBoreholeId(),
                request.initialTelemetry()
        );
        drillingTelemetryService.saveDrillingTelemetryBatch(telemetryBatch);

        return boreholeMapper.toResponse(savedBorehole);
    }

    private void validateUniqueCode(String boreholeCode) {
        if (boreholeRepository.findByBoreholeCode(boreholeCode).isPresent()) {
            throw new IllegalArgumentException("Скважина с кодом '" + boreholeCode + "' уже существует");
        }
    }
}