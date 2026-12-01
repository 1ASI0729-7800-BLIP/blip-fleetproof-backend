package com.blip.fleetproof.platform.vehicleMonitoring.application.internal.scheduling;

import com.blip.fleetproof.platform.subscriptionManagement.domain.model.valueobjects.PlanFrequency;
import java.time.Instant;
import java.time.ZoneOffset;

public final class ReportCadence {
    private ReportCadence() { }
    public static Instant next(Instant previous, PlanFrequency frequency) {
        var date = previous.atZone(ZoneOffset.UTC);
        return switch (frequency) {
            case WEEKLY -> date.plusWeeks(1).toInstant();
            case MONTHLY -> date.plusMonths(1).toInstant();
            case ANNUAL -> date.plusYears(1).toInstant();
            default -> throw new IllegalArgumentException("A periodic report needs a paid frequency");
        };
    }
}
