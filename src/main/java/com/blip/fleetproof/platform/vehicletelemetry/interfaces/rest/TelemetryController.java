package com.blip.fleetproof.platform.vehicletelemetry.interfaces.rest;

import com.blip.fleetproof.platform.vehicletelemetry.application.internal.TelemetryApplicationService;
import com.blip.fleetproof.platform.vehicletelemetry.interfaces.rest.resources.CreateTelemetryReadingResource;
import com.blip.fleetproof.platform.vehicletelemetry.interfaces.rest.resources.TelemetryReadingResource;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Vehicle Telemetry", description = "IoT readings and automatically detected vehicle risks")
public class TelemetryController {
    private final TelemetryApplicationService service;
    private final com.blip.fleetproof.platform.vehicletelemetry.application.internal.TelemetryDeviceApplicationService deviceService;
    private final VehicleApplicationService vehicleService;

    public TelemetryController(TelemetryApplicationService service,
                               com.blip.fleetproof.platform.vehicletelemetry.application.internal.TelemetryDeviceApplicationService deviceService,
                               VehicleApplicationService vehicleService) {
        this.service = service;
        this.deviceService = deviceService;
        this.vehicleService = vehicleService;
    }

    @PostMapping(value = "/telemetry-devices", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Register or update a simulated or physical IoT device and its thresholds")
    public ResponseEntity<com.blip.fleetproof.platform.vehicletelemetry.interfaces.rest.resources.TelemetryDeviceResource> registerDevice(
            @RequestBody com.blip.fleetproof.platform.vehicletelemetry.interfaces.rest.resources.TelemetryDeviceRequest resource,
            HttpServletRequest request) {
        requireVehicleOwner(request, resource.vehicleId());
        return ResponseEntity.status(HttpStatus.CREATED).body(deviceService.register(resource));
    }

    @GetMapping("/telemetry-devices")
    @Operation(summary = "List registered IoT devices, optionally filtered by vehicle")
    public List<com.blip.fleetproof.platform.vehicletelemetry.interfaces.rest.resources.TelemetryDeviceResource> findDevices(
            @RequestParam(required = false) Long vehicleId, HttpServletRequest request) {
        if (vehicleId != null) requireVehicleOwner(request, vehicleId);
        var userId = RequestIdentity.userId(request);
        return deviceService.findAll(vehicleId).stream().filter(item -> item.userId().equals(userId)).toList();
    }

    @PostMapping(value = "/telemetry-readings", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Receive an IoT telemetry reading and trigger the risk process")
    public ResponseEntity<TelemetryReadingResource> create(@RequestBody CreateTelemetryReadingResource resource,
                                                            HttpServletRequest request) {
        requireVehicleOwner(request, resource.vehicleId());
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(resource));
    }

    @GetMapping("/telemetry-readings")
    @Operation(summary = "List recent telemetry, optionally filtered by vehicle")
    public List<TelemetryReadingResource> findAll(@RequestParam(required = false) Long vehicleId,
                                                  @RequestParam(defaultValue = "50") int limit,
                                                  HttpServletRequest request) {
        if (vehicleId != null) requireVehicleOwner(request, vehicleId);
        var userId = RequestIdentity.userId(request);
        return service.findAll(vehicleId, limit).stream().filter(item -> item.userId().equals(userId)).toList();
    }

    @GetMapping("/vehicles/{vehicleId}/telemetry/latest")
    @Operation(summary = "Get the most recent telemetry reading of a vehicle")
    public TelemetryReadingResource findLatest(@PathVariable Long vehicleId, HttpServletRequest request) {
        requireVehicleOwner(request, vehicleId);
        return service.findLatest(vehicleId);
    }

    private void requireVehicleOwner(HttpServletRequest request, Long vehicleId) {
        RequestIdentity.requireOwner(request, vehicleService.findById(vehicleId).getUserId());
    }
}
