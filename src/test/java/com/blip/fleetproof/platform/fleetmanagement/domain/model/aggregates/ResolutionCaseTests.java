package com.blip.fleetproof.platform.fleetmanagement.domain.model.aggregates;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResolutionCaseTests {
    @Test
    void manualCaseDoesNotRequireReportFinding() {
        var value = new ResolutionCase(1L, 2L, null, "", "Inspect vehicle", "Operator",
                "2026-12-01", "open", "", "", null);
        assertEquals("", value.getFindingId());
        assertNotNull(value.getCreatedAt());
    }

    @Test
    void reportCaseStillRequiresFinding() {
        assertThrows(IllegalArgumentException.class, () -> new ResolutionCase(1L, 2L, 3L,
                "", "Inspect vehicle", "Operator", "2026-12-01", "open", "", "", null));
    }

    @Test
    void missingDueDateIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ResolutionCase(1L, 2L, null,
                "", "Inspect vehicle", "Operator", "", "open", "", "", null));
    }
}
