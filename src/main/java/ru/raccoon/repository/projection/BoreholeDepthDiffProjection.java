package ru.raccoon.repository.projection;

import java.math.BigDecimal;
import java.time.Instant;

public interface BoreholeDepthDiffProjection {
    Long getBoreholeId();
    String getBoreholeCode();
    Instant getMeasuredAt();
    BigDecimal getCurrentDepth();
    BigDecimal getDepthDiff();
}