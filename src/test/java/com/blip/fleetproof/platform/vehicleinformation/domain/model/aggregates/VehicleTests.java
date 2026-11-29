package com.blip.fleetproof.platform.vehicleinformation.domain.model.aggregates;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleTests {

    @Test
    void acceptsZeroAsUnassignedFleet() {
        var vehicle = vehicle(0L);

        assertThat(vehicle.getFleetId()).isZero();
    }

    @Test
    void rejectsNegativeFleetIdentifier() {
        assertThatThrownBy(() -> vehicle(-1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("fleetId must not be negative");
    }

    private Vehicle vehicle(Long fleetId) {
        return new Vehicle(2L, fleetId, "ABC-123", "Toyota", "Corolla", 2022,
                "Gonzalo Quintanilla", "9BRBLWHE0N0000001", "Gonzalo Quintanilla");
    }
}
