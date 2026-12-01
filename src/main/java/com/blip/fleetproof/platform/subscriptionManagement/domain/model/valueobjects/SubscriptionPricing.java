package com.blip.fleetproof.platform.subscriptionManagement.domain.model.valueobjects;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Public tariff per plate. Business discounts require five registered vehicles. */
public final class SubscriptionPricing {
    public static final int BUSINESS_MINIMUM = 5;
    private SubscriptionPricing() { }
    public static BigDecimal amount(PlanFrequency plan, boolean company, int registeredVehicles) {
        var base = switch (plan) {
            case WEEKLY -> new BigDecimal("9.00");
            case MONTHLY -> new BigDecimal("25.00");
            case ANNUAL -> new BigDecimal("190.00");
            default -> throw new IllegalArgumentException("Choose a weekly, monthly or annual plan");
        };
        return base.multiply(company && registeredVehicles >= BUSINESS_MINIMUM
                ? new BigDecimal("0.80") : BigDecimal.ONE).setScale(2, RoundingMode.HALF_UP);
    }
}
