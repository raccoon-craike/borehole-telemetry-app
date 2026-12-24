package ru.raccoon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(
        name = "drilling_telemetry",
        indexes = {
                @Index(name = "idx_telemetry_borehole_time", columnList = "borehole_id, measured_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class DrillingTelemetry {

    @EmbeddedId
    private DrillingTelemetryId id;

    @MapsId("boreholeId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "borehole_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_telemetry_borehole")
    )
    private Borehole borehole;

    @Column(name = "depth", precision = 10, scale = 3, nullable = false)
    private BigDecimal depth;

    // Удобный конструктор для быстрой вставки замеров без загрузки объекта Borehole из БД
    public DrillingTelemetry(Borehole boreholeReference, OffsetDateTime measuredAt, BigDecimal depth) {
        this.id = new DrillingTelemetryId(boreholeReference.getBoreholeId(), measuredAt);
        this.borehole = boreholeReference;
        this.depth = depth;
    }
}