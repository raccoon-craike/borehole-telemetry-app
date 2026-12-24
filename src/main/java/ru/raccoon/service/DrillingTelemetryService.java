package ru.raccoon.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.raccoon.dto.response.DrillingTelemetryItemResponse;
import ru.raccoon.dto.request.DrillingTelemetryIngestRequest;
import ru.raccoon.dto.response.BoreholeDepthDiffResponse;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.exception.BoreholeNotFoundException;
import ru.raccoon.mapper.DrillingTelemetryMapper;
import ru.raccoon.repository.BoreholeRepository;
import ru.raccoon.repository.DrillingTelemetryRepository;

import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DrillingTelemetryService {

    private static final String BATCH_INSERT_SQL = """
        INSERT INTO drilling_telemetry (borehole_id, measured_at, depth) 
        VALUES (?, ?, ?) 
        ON CONFLICT (borehole_id, measured_at) DO NOTHING
        """;

    private final DrillingTelemetryRepository drillingTelemetryRepository;
    private final DrillingTelemetryMapper drillingTelemetryMapper;
    private final JdbcTemplate jdbcTemplate;
    private final BoreholeRepository boreholeRepository;

    /**
     * Пакетное сохранение телеметрии с буровой (оптимизировано под 500+ записей/сек).
     */
    @Transactional
    public void saveDrillingTelemetryBatch(List<DrillingTelemetryIngestRequest> batch) {
        if (batch == null || batch.isEmpty()) {
            return;
        }

        jdbcTemplate.batchUpdate(
                BATCH_INSERT_SQL,
                batch,
                500,
                (ps, item) -> {
                    ps.setLong(1, item.boreholeId());
                    ps.setObject(2, item.measuredAt());
                    ps.setBigDecimal(3, item.depth());
                }
        );
    }

    /**
     * Получение текущей разницы глубин по всем активным скважинам.
     */
    @Transactional(readOnly = true)
    public List<BoreholeDepthDiffResponse> getLatestDepthDiffForActiveBoreholes() {
        var projections = drillingTelemetryRepository.findLatestDepthDiffForAllActiveBoreholes();
        return drillingTelemetryMapper.toResponseList(projections);
    }

    /**
     * Получение истории изменения глубины по конкретной скважине за последние N минут.
     */
    @Transactional(readOnly = true)
    public List<BoreholeDepthDiffResponse> getBoreholeDepthHistory(Long boreholeId, int minutesBack) {
        OffsetDateTime fromTime = OffsetDateTime.now().minusMinutes(minutesBack);
        var projections = drillingTelemetryRepository.findDepthDiffHistoryByBorehole(boreholeId, fromTime);
        return drillingTelemetryMapper.toResponseList(projections);
    }

    /**
     * Получить телеметрию по конкретной скважине с пагинацией и опциональным фильтром по времени [from, to].
     */
    @Transactional(readOnly = true)
    public Page<DrillingTelemetryItemResponse> getAllDrillingTelemetryByBorehole(
            Long boreholeId,
            OffsetDateTime from,
            OffsetDateTime to,
            Pageable pageable
    ) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Параметр 'from' не может быть позже параметра 'to'");
        }

        if (!boreholeRepository.existsById(boreholeId)) {
            throw new BoreholeNotFoundException("Скважина с ID " + boreholeId + " не найдена");
        }

        Page<DrillingTelemetry> page;
        if (from != null && to != null) {
            page = drillingTelemetryRepository.findAllByIdBoreholeIdAndIdMeasuredAtBetweenOrderByIdMeasuredAtDesc(
                    boreholeId, from, to, pageable
            );
        } else if (from != null) {
            page = drillingTelemetryRepository.findAllByIdBoreholeIdAndIdMeasuredAtGreaterThanEqualOrderByIdMeasuredAtDesc(
                    boreholeId, from, pageable
            );
        } else if (to != null) {
            page = drillingTelemetryRepository.findAllByIdBoreholeIdAndIdMeasuredAtLessThanEqualOrderByIdMeasuredAtDesc(
                    boreholeId, to, pageable
            );
        } else {
            page = drillingTelemetryRepository.findAllByIdBoreholeIdOrderByIdMeasuredAtDesc(
                    boreholeId, pageable
            );
        }

        return page.map(drillingTelemetryMapper::toItemResponse);
    }
}
