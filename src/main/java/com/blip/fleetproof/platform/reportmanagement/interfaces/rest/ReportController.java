package com.blip.fleetproof.platform.reportmanagement.interfaces.rest;

import com.blip.fleetproof.platform.reportmanagement.application.internal.ReportApplicationService;
import com.blip.fleetproof.platform.reportmanagement.application.internal.ReportSourceAssessmentService;
import com.blip.fleetproof.platform.reportmanagement.domain.model.aggregates.VehicleReport;
import com.blip.fleetproof.platform.reportmanagement.domain.model.valueobjects.Finding;
import com.blip.fleetproof.platform.reportmanagement.domain.model.valueobjects.SourceCheck;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import com.blip.fleetproof.platform.shared.interfaces.rest.security.RequestIdentity;
import com.blip.fleetproof.platform.vehicleinformation.application.internal.VehicleApplicationService;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/reports")
public class ReportController {
    private final ReportApplicationService service;
    private final ReportSourceAssessmentService sourceAssessmentService;
    private final VehicleApplicationService vehicleService;
    public ReportController(ReportApplicationService service, ReportSourceAssessmentService sourceAssessmentService,
                            VehicleApplicationService vehicleService) {
        this.service = service;
        this.sourceAssessmentService = sourceAssessmentService;
        this.vehicleService = vehicleService;
    }
    @GetMapping public List<ReportResource> all(@RequestParam(required = false) Long vehicleId, HttpServletRequest request) { return service.findAll(RequestIdentity.userId(request), vehicleId).stream().map(ReportResource::from).toList(); }
    @GetMapping("/{id}") public ReportResource one(@PathVariable Long id, HttpServletRequest request) { var report = service.findById(id); RequestIdentity.requireOwner(request, report.getUserId()); return ReportResource.from(report); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public ReportResource create(@Valid @RequestBody ReportRequest r, HttpServletRequest request) { RequestIdentity.requireOwner(request, r.userId()); RequestIdentity.requireOwner(request, vehicleService.findById(r.vehicleId()).getUserId()); return ReportResource.from(service.create(r.domain())); }
    @GetMapping("/source-checks")
    public List<SourceResource> sourceChecks(@RequestParam String plate, @RequestParam @Positive Integer version) {
        return sourceAssessmentService.assess(plate, version).stream().map(SourceResource::from).toList();
    }

    public record FindingResource(@NotBlank String id, @NotBlank String descriptionKey, @Pattern(regexp = "medium|high") String severity, @NotBlank String source) { Finding domain() { return new Finding(id, descriptionKey, severity, source); } static FindingResource from(Finding f) { return new FindingResource(f.id(), f.descriptionKey(), f.severity(), f.source()); } }
    public record SourceResource(@NotBlank String name, @Pattern(regexp = "available|unavailable") String status, String checkedAt, String evidence, List<@Valid FindingResource> findings) { SourceCheck domain() { return new SourceCheck(name, status, checkedAt, evidence, findings == null ? List.of() : findings.stream().map(FindingResource::domain).toList()); } static SourceResource from(SourceCheck s) { return new SourceResource(s.name(), s.status(), s.checkedAt(), s.evidence(), s.findings().stream().map(FindingResource::from).toList()); } }
    public record ReportRequest(@NotNull @Positive Long userId, @NotNull @Positive Long vehicleId, @NotBlank String plate, String createdAt, @NotNull @Positive Integer version, List<@Valid SourceResource> sources) { VehicleReport domain() { return new VehicleReport(userId, vehicleId, plate, createdAt, version, sources == null ? List.of() : sources.stream().map(SourceResource::domain).toList()); } }
    public record ReportResource(Long id, Long userId, Long vehicleId, String plate, String createdAt, Integer version, List<SourceResource> sources, String risk, boolean complete) { static ReportResource from(VehicleReport r) { return new ReportResource(r.getId(), r.getUserId(), r.getVehicleId(), r.getPlate(), r.getCreatedAt(), r.getVersion(), r.getSources().stream().map(SourceResource::from).toList(), r.risk(), r.isComplete()); } }
}
