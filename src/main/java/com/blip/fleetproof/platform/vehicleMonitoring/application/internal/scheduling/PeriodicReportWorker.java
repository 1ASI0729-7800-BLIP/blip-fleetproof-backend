package com.blip.fleetproof.platform.vehicleMonitoring.application.internal.scheduling;

import com.blip.fleetproof.platform.subscriptionManagement.domain.repositories.SubscriptionRepository;
import com.blip.fleetproof.platform.userManagement.infrastructure.persistence.jpa.repositories.UserJpaRepository;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.repositories.MonitoringRepository;
import com.blip.fleetproof.platform.vehicleinformation.application.internal.VehicleApplicationService;
import com.blip.fleetproof.platform.reportmanagement.application.internal.ReportApplicationService;
import com.blip.fleetproof.platform.reportmanagement.application.internal.ReportSourceAssessmentService;
import com.blip.fleetproof.platform.reportmanagement.domain.model.aggregates.VehicleReport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;

@Service
public class PeriodicReportWorker {
    private final MonitoringRepository monitoring;
    private final SubscriptionRepository subscriptions;
    private final UserJpaRepository users;
    private final VehicleApplicationService vehicles;
    private final ReportApplicationService reports;
    private final ReportSourceAssessmentService sources;
    public PeriodicReportWorker(MonitoringRepository monitoring, SubscriptionRepository subscriptions,
            UserJpaRepository users, VehicleApplicationService vehicles, ReportApplicationService reports,
            ReportSourceAssessmentService sources) {
        this.monitoring=monitoring; this.subscriptions=subscriptions; this.users=users;
        this.vehicles=vehicles; this.reports=reports; this.sources=sources;
    }
    /** Owner lock and transaction keep creation and lastCycle atomic across application instances. */
    @Transactional
    public boolean run(Long monitoringId, Long userId, Instant now) {
        users.lockForSubscription(userId).orElseThrow();
        var item=monitoring.findById(monitoringId).orElseThrow();
        if (!item.getUserId().equals(userId) || !item.isActive()) return false;
        var plan=subscriptions.findAllByUserId(item.getUserId()).stream()
                .filter(s -> s.isActive() && item.getVehicleId().equals(s.getVehicleId()) && s.getPlan().requiresPayment())
                .findFirst();
        if (plan.isEmpty() || (item.getLastCycle()!=null && ReportCadence.next(item.getLastCycle(), plan.get().getPlan()).isAfter(now))) return false;
        var vehicle=vehicles.findById(item.getVehicleId());
        if (!vehicle.getUserId().equals(item.getUserId())) return false;
        int version=reports.findAll(item.getUserId(),item.getVehicleId()).stream().mapToInt(VehicleReport::getVersion).max().orElse(0)+1;
        reports.create(new VehicleReport(item.getUserId(),item.getVehicleId(),vehicle.getPlate(),now.toString(),version,sources.assess(vehicle.getPlate(),version)));
        item.recordCycle(now); monitoring.save(item);
        return true;
    }
}
