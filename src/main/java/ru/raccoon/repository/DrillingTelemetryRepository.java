package ru.raccoon.repository;


import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.raccoon.entity.DrillingTelemetry;
import ru.raccoon.entity.DrillingTelemetryId;
import ru.raccoon.repository.projection.BoreholeDepthDiffProjection;

import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface DrillingTelemetryRepository extends JpaRepository<DrillingTelemetry, DrillingTelemetryId> {

    /**
     * Получает последнюю разницу глубин по всем активным скважинам.
     * Использует покрывающий индекс idx_telemetry_borehole_time через LATERAL JOIN.
     */
    @Query(value = """
        SELECT 
            b.borehole_id            AS boreholeId,
            b.borehole_code          AS boreholeCode,
            t.measured_at            AS measuredAt,
            t.depth                  AS currentDepth,
            (t.depth - t.prev_depth) AS depthDiff
        FROM boreholes b
        CROSS JOIN LATERAL (
            SELECT 
                measured_at,
                depth,
                LEAD(depth) OVER (ORDER BY measured_at DESC) AS prev_depth
            FROM (
                SELECT measured_at, depth
                FROM drilling_telemetry
                WHERE borehole_id = b.borehole_id
                ORDER BY measured_at DESC
                LIMIT 2
            ) last_two
            ORDER BY measured_at DESC
            LIMIT 1
        ) t
        WHERE b.is_active = true 
          AND t.prev_depth IS NOT NULL
        """, nativeQuery = true)
    List<BoreholeDepthDiffProjection> findLatestDepthDiffForAllActiveBoreholes();

    /**
     * Получает историю изменения глубины по конкретной скважине за указанный период.
     */
    @Query(value = """
        SELECT 
            t.borehole_id   AS boreholeId,
            b.borehole_code AS boreholeCode,
            t.measured_at   AS measuredAt,
            t.depth         AS currentDepth,
            (t.depth - LAG(t.depth) OVER (ORDER BY t.measured_at)) AS depthDiff
        FROM drilling_telemetry t
        JOIN boreholes b ON b.borehole_id = t.borehole_id
        WHERE t.borehole_id = :boreholeId
          AND t.measured_at >= :fromTime
        ORDER BY t.measured_at DESC
        """, nativeQuery = true)
    List<BoreholeDepthDiffProjection> findDepthDiffHistoryByBorehole(
            @Param("boreholeId") Long boreholeId,
            @Param("fromTime") OffsetDateTime fromTime
    );

    @Query(value = """
    SELECT t.*
    FROM unnest(CAST(:boreholeIds AS bigint[])) AS b_id
    CROSS JOIN LATERAL (
        SELECT *
        FROM drilling_telemetry
        WHERE borehole_id = b_id
        ORDER BY measured_at DESC
        LIMIT :limitPerBorehole
    ) t
    """, nativeQuery = true)
    List<DrillingTelemetry> findLatestTelemetryByBoreholeIds(
            @Param("boreholeIds") Long[] boreholeIds,
            @Param("limitPerBorehole") int limitPerBorehole
    );

    Page<DrillingTelemetry> findAllByIdBoreholeIdOrderByIdMeasuredAtDesc(
            Long boreholeId,
            Pageable pageable
    );

    Page<DrillingTelemetry> findAllByIdBoreholeIdAndIdMeasuredAtGreaterThanEqualOrderByIdMeasuredAtDesc(
            Long boreholeId,
            OffsetDateTime from,
            Pageable pageable
    );

    Page<DrillingTelemetry> findAllByIdBoreholeIdAndIdMeasuredAtLessThanEqualOrderByIdMeasuredAtDesc(
            Long boreholeId,
            OffsetDateTime to,
            Pageable pageable
    );

    Page<DrillingTelemetry> findAllByIdBoreholeIdAndIdMeasuredAtBetweenOrderByIdMeasuredAtDesc(
            Long boreholeId,
            OffsetDateTime from,
            OffsetDateTime to,
            Pageable pageable
    );

}