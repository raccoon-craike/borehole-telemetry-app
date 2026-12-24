package ru.raccoon.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "boreholes")
@Getter
@Setter
@NoArgsConstructor
public class Borehole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "borehole_id", nullable = false)
    private Long boreholeId;

    @Column(name = "borehole_code", length = 64, nullable = false, unique = true)
    private String boreholeCode;

    @Column(name = "field_name", length = 128)
    private String fieldName;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

}
