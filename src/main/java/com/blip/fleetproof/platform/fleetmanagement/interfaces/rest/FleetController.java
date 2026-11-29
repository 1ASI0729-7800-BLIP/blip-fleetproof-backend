package com.blip.fleetproof.platform.fleetmanagement.interfaces.rest;

import com.blip.fleetproof.platform.fleetmanagement.application.internal.FleetApplicationService;
import com.blip.fleetproof.platform.fleetmanagement.domain.model.aggregates.Fleet;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import com.blip.fleetproof.platform.shared.interfaces.rest.security.RequestIdentity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/fleets")
public class FleetController {
    private final FleetApplicationService service;
    public FleetController(FleetApplicationService service) { this.service = service; }
    @GetMapping public List<FleetResource> all(HttpServletRequest request) { return service.findAll(RequestIdentity.userId(request)).stream().map(FleetResource::from).toList(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public FleetResource create(@Valid @RequestBody FleetRequest r, HttpServletRequest request) { RequestIdentity.requireOwner(request, r.userId()); return FleetResource.from(service.create(new Fleet(r.userId(), r.name()))); }
    public record FleetRequest(@NotNull @Positive Long userId, @NotBlank String name) {}
    public record FleetResource(Long id, Long userId, String name) { static FleetResource from(Fleet f) { return new FleetResource(f.getId(), f.getUserId(), f.getName()); } }
}
