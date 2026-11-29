package com.blip.fleetproof.platform.shared.infrastructure.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordServiceTests {
    private final PasswordService service = new PasswordService();

    @Test
    void encodesAndVerifiesPlainTextPassword() {
        var encoded = service.encode("FleetProof2026");

        assertNotEquals("FleetProof2026", encoded);
        assertTrue(service.matches("FleetProof2026", encoded));
        assertFalse(service.matches("incorrect", encoded));
    }

    @Test
    void acceptsLegacySha256Value() {
        assertTrue(service.matches("FleetProof2026",
                "c19e7b46b1aa5056744caeede1b32f83b2637ac51e877ba2dad919f3b5b425f7"));
    }
}
