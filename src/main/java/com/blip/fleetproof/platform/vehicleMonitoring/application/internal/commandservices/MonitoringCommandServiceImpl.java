package com.blip.fleetproof.platform.vehicleMonitoring.application.internal.commandservices;

import com.blip.fleetproof.platform.shared.domain.exceptions.ConflictException;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.model.aggregates.Monitoring;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.model.commands.CreateMonitoringCommand;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.model.commands.UpdateMonitoringCommand;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.repositories.MonitoringRepository;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.services.MonitoringCommandService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class MonitoringCommandServiceImpl implements MonitoringCommandService {

    private final MonitoringRepository monitoringRepository;
    private final com.blip.fleetproof.platform.subscriptionManagement.domain.repositories.SubscriptionRepository subscriptions;

    public MonitoringCommandServiceImpl(MonitoringRepository monitoringRepository,
            com.blip.fleetproof.platform.subscriptionManagement.domain.repositories.SubscriptionRepository subscriptions) {
        this.monitoringRepository = monitoringRepository;
        this.subscriptions = subscriptions;
    }

    private void requirePlan(Long userId, Long vehicleId) {
        if (subscriptions.findAllByUserId(userId).stream().noneMatch(s -> s.isActive() && vehicleId.equals(s.getVehicleId())))
            throw new ConflictException("Activate a subscription for this plate before starting monitoring");
    }

    @Override
    @Transactional
    public Monitoring handle(CreateMonitoringCommand command) {
        requirePlan(command.userId(), command.vehicleId());
        if (monitoringRepository.existsByVehicleId(command.vehicleId()))
            throw new ConflictException("Vehicle %d is already being monitored".formatted(command.vehicleId()));
        return monitoringRepository.save(new Monitoring(command));
    }

    @Override
    @Transactional
    public Optional<Monitoring> handle(UpdateMonitoringCommand command) {
        return monitoringRepository.findById(command.monitoringId())
                .map(monitoring -> {
                    if (command.status() != com.blip.fleetproof.platform.vehicleMonitoring.domain.model.valueobjects.MonitoringStatus.PAUSED)
                        requirePlan(monitoring.getUserId(), monitoring.getVehicleId());
                    return monitoringRepository.save(monitoring.update(command));
                });
    }
}
