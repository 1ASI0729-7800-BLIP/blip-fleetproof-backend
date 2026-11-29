package com.blip.fleetproof.platform.reportmanagement.application.internal;

import com.blip.fleetproof.platform.reportmanagement.domain.model.aggregates.VehicleReport;
import com.blip.fleetproof.platform.reportmanagement.domain.model.valueobjects.SourceCheck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class ReportApplicationServiceTests {

    @Autowired
    private ReportApplicationService service;

    @Test
    void createsAndReadsReportWithCompleteSourceEvidence() {
        var evidence = "Official provider integration is not configured".repeat(12);
        var sources = List.of(
                source("SUNARP", evidence),
                source("SAT", evidence),
                source("CITV", evidence),
                source("SOAT", evidence)
        );
        var report = new VehicleReport(2L, 1L, "ABC-123", "2026-11-29T20:43:11.733797881Z", 1, sources);

        var saved = service.create(report);
        var restored = service.findById(saved.getId());

        assertThat(restored.getSources()).hasSize(4);
        assertThat(restored.getSources().getFirst().evidence()).isEqualTo(evidence);
        assertThat(restored.getCreatedAt()).isEqualTo("2026-11-29T20:43:11.733797881Z");
    }

    private SourceCheck source(String name, String evidence) {
        return new SourceCheck(name, "unavailable", "2026-11-29T20:43:11.733797881Z", evidence, List.of());
    }
}
