package ru.raccoon.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.OffsetDateTime;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class DrillingTelemetryId implements Serializable {

    @Column(name = "borehole_id", nullable = false)
    private Long boreholeId;

    @Column(name = "measured_at", nullable = false)
    private OffsetDateTime measuredAt;
}