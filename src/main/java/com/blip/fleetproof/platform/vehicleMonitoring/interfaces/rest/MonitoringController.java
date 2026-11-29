package com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest;

import com.blip.fleetproof.platform.vehicleMonitoring.domain.model.queries.GetMonitoringByIdQuery;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.model.queries.GetMonitoringByUserIdQuery;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.services.MonitoringCommandService;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.services.MonitoringQueryService;
import com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest.resources.CreateMonitoringResource;
import com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest.resources.MonitoringResource;
import com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest.resources.UpdateMonitoringResource;
import com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest.transform.CreateMonitoringCommandFromResourceAssembler;
import com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest.transform.MonitoringResourceFromEntityAssembler;
import com.blip.fleetproof.platform.vehicleMonitoring.interfaces.rest.transform.UpdateMonitoringCommandFromResourceAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import com.blip.fleetproof.platform.shared.interfaces.rest.security.RequestIdentity;
import com.blip.fleetproof.platform.vehicleinformation.application.internal.VehicleApplicationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/api/v1/monitoring", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Monitoring", description = "Continuous vehicle monitoring")
public class MonitoringController {

    private final MonitoringCommandService monitoringCommandService;
    private final MonitoringQueryService monitoringQueryService;
    private final VehicleApplicationService vehicleService;

    public MonitoringController(MonitoringCommandService monitoringCommandService,
                                MonitoringQueryService monitoringQueryService,
                                VehicleApplicationService vehicleService) {
        this.monitoringCommandService = monitoringCommandService;
        this.monitoringQueryService = monitoringQueryService;
        this.vehicleService = vehicleService;
    }

    @GetMapping
    @Operation(summary = "List monitorings, optionally filtered by userId")
    public List<MonitoringResource> getMonitorings(@RequestParam(required = false) Long userId,
                                                    HttpServletRequest request) {
        var authenticatedUserId = RequestIdentity.userId(request);
        var monitorings = monitoringQueryService.handle(new GetMonitoringByUserIdQuery(authenticatedUserId));
        return monitorings.stream().map(MonitoringResourceFromEntityAssembler::toResourceFromEntity).toList();
    }

    @GetMapping("/{monitoringId}")
    @Operation(summary = "Get a monitoring by id")
    public ResponseEntity<MonitoringResource> getMonitoringById(@PathVariable Long monitoringId,
                                                                 HttpServletRequest request) {
        return monitoringQueryService.handle(new GetMonitoringByIdQuery(monitoringId))
                .filter(item -> item.getUserId().equals(RequestIdentity.userId(request)))
                .map(MonitoringResourceFromEntityAssembler::toResourceFromEntity)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Start monitoring a vehicle (409 if it is already monitored)")
    public ResponseEntity<MonitoringResource> createMonitoring(@RequestBody CreateMonitoringResource resource,
                                                                 HttpServletRequest request) {
        RequestIdentity.requireOwner(request, resource.userId());
        RequestIdentity.requireOwner(request, vehicleService.findById(resource.vehicleId()).getUserId());
        var command = CreateMonitoringCommandFromResourceAssembler.toCommandFromResource(resource);
        var monitoring = monitoringCommandService.handle(command);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(MonitoringResourceFromEntityAssembler.toResourceFromEntity(monitoring));
    }

    @PutMapping("/{monitoringId}")
    @Operation(summary = "Pause/resume a monitoring or record a completed cycle")
    public ResponseEntity<MonitoringResource> updateMonitoring(@PathVariable Long monitoringId,
                                                               @RequestBody UpdateMonitoringResource resource,
                                                               HttpServletRequest request) {
        RequestIdentity.requireOwner(request, resource.userId());
        RequestIdentity.requireOwner(request, vehicleService.findById(resource.vehicleId()).getUserId());
        var existing = monitoringQueryService.handle(new GetMonitoringByIdQuery(monitoringId));
        if (existing.isEmpty() || !existing.get().getUserId().equals(RequestIdentity.userId(request)))
            return ResponseEntity.notFound().build();
        var command = UpdateMonitoringCommandFromResourceAssembler.toCommandFromResource(monitoringId, resource);
        return monitoringCommandService.handle(command)
                .map(MonitoringResourceFromEntityAssembler::toResourceFromEntity)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
