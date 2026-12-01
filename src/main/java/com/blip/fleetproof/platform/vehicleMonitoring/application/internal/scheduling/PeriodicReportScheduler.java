package com.blip.fleetproof.platform.vehicleMonitoring.application.internal.scheduling;

import com.blip.fleetproof.platform.vehicleMonitoring.domain.repositories.MonitoringRepository;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Instant;

@Component
@EnableScheduling
public class PeriodicReportScheduler {
    private static final Logger LOG=LoggerFactory.getLogger(PeriodicReportScheduler.class);
    private final MonitoringRepository monitoring;
    private final PeriodicReportWorker worker;
    public PeriodicReportScheduler(MonitoringRepository monitoring, PeriodicReportWorker worker) {
        this.monitoring=monitoring; this.worker=worker;
    }
    @Scheduled(fixedDelayString="${app.monitoring.poll-milliseconds:60000}",initialDelayString="${app.monitoring.poll-milliseconds:60000}")
    public void checkDueReports() {
        for (var item:monitoring.findAll()) {
            if (!item.isActive()) continue;
            try { worker.run(item.getId(),item.getUserId(),Instant.now()); }
            catch (RuntimeException failure) { LOG.warn("Periodic report could not be generated for monitoring {}",item.getId()); }
        }
    }
}
