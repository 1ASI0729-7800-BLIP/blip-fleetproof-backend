package com.blip.fleetproof.platform.subscriptionManagement;

import com.blip.fleetproof.platform.subscriptionManagement.application.internal.commandservices.SubscriptionCommandServiceImpl;
import com.blip.fleetproof.platform.subscriptionManagement.domain.model.commands.*;
import com.blip.fleetproof.platform.subscriptionManagement.domain.model.valueobjects.*;
import com.blip.fleetproof.platform.subscriptionManagement.domain.repositories.SubscriptionRepository;
import com.blip.fleetproof.platform.userManagement.domain.model.aggregates.User;
import com.blip.fleetproof.platform.userManagement.domain.model.valueobjects.AccountType;
import com.blip.fleetproof.platform.userManagement.infrastructure.persistence.jpa.entities.UserPersistenceEntity;
import com.blip.fleetproof.platform.userManagement.infrastructure.persistence.jpa.repositories.UserJpaRepository;
import com.blip.fleetproof.platform.vehicleinformation.application.internal.VehicleApplicationService;
import com.blip.fleetproof.platform.vehicleinformation.domain.model.aggregates.Vehicle;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.model.commands.CreateMonitoringCommand;
import com.blip.fleetproof.platform.vehicleMonitoring.domain.services.MonitoringCommandService;
import com.blip.fleetproof.platform.vehicleMonitoring.application.internal.scheduling.*;
import com.blip.fleetproof.platform.reportmanagement.application.internal.ReportApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class SubscriptionWorkflowTests {
    @Autowired SubscriptionCommandServiceImpl subscriptions;
    @Autowired SubscriptionRepository repository;
    @Autowired UserJpaRepository users;
    @Autowired VehicleApplicationService vehicles;
    @Autowired MonitoringCommandService monitoring;
    @Autowired PeriodicReportWorker worker;
    @Autowired ReportApplicationService reports;
    Long user(AccountType type) {
        return users.saveAndFlush(new UserPersistenceEntity(new User("Tester",UUID.randomUUID()+"@example.test","BLIP",type,"test-hash"))).getId();
    }
    private static final java.util.concurrent.atomic.AtomicInteger PLATES = new java.util.concurrent.atomic.AtomicInteger();
    Long vehicle(Long user,int i) {
        return vehicles.create(new Vehicle(user,0L,String.format("T%02d-%03d",i,PLATES.incrementAndGet()),"Toyota","Corolla",2024,"Tester","","")).getId();
    }
    CreateSubscriptionCommand command(Long user,Long vehicle,PlanFrequency plan,String price) {
        return new CreateSubscriptionCommand(user,plan,1,SubscriptionStatus.ACTIVE,new BigDecimal(price),vehicle);
    }
    @Test void permitsSeparatePlansForTwoPlatesAndRejectsDuplicates() {
        var u=user(AccountType.PERSONAL);var v1=vehicle(u,1);var v2=vehicle(u,2);
        subscriptions.handle(command(u,v1,PlanFrequency.WEEKLY,"9"));
        subscriptions.handle(command(u,v2,PlanFrequency.MONTHLY,"25"));
        assertEquals(2,repository.findAllByUserId(u).size());
        assertThrows(IllegalStateException.class,()->subscriptions.handle(command(u,v1,PlanFrequency.WEEKLY,"9")));
    }
    @Test void rejectsForeignVehiclesAndTamperedPrices() {
        var u=user(AccountType.PERSONAL);var foreign=vehicle(user(AccountType.PERSONAL),1);var own=vehicle(u,2);
        assertThrows(IllegalArgumentException.class,()->subscriptions.handle(command(u,foreign,PlanFrequency.WEEKLY,"9")));
        assertThrows(IllegalArgumentException.class,()->subscriptions.handle(command(u,own,PlanFrequency.WEEKLY,"0.01")));
    }
    @Test void discountsCompanyOnlyAtFiveRegisteredVehicles() {
        var u=user(AccountType.COMPANY);Long first=null;
        for(int i=0;i<4;i++) {var id=vehicle(u,i);if(first==null)first=id;}
        final var firstId=first;
        assertThrows(IllegalArgumentException.class,()->subscriptions.handle(command(u,firstId,PlanFrequency.WEEKLY,"7.20")));
        vehicle(u,5);
        var saved=subscriptions.handle(command(u,first,PlanFrequency.WEEKLY,"7.20"));
        assertEquals(0,saved.getAmount().compareTo(new BigDecimal("7.20")));
        assertEquals(new BigDecimal("20.00"),SubscriptionPricing.amount(PlanFrequency.MONTHLY,true,5));
        assertEquals(new BigDecimal("152.00"),SubscriptionPricing.amount(PlanFrequency.ANNUAL,true,5));
        assertEquals(new BigDecimal("9.00"),SubscriptionPricing.amount(PlanFrequency.WEEKLY,false,25));
    }
    @Test void updatesOnePlateWithoutReplacingAnother() {
        var u=user(AccountType.PERSONAL);var v1=vehicle(u,1);var v2=vehicle(u,2);
        var first=subscriptions.handle(command(u,v1,PlanFrequency.WEEKLY,"9"));
        var second=subscriptions.handle(command(u,v2,PlanFrequency.MONTHLY,"25"));
        subscriptions.handle(new UpdateSubscriptionCommand(first.getId(),u,PlanFrequency.ANNUAL,1,SubscriptionStatus.ACTIVE,new BigDecimal("190"),v1));
        assertEquals(PlanFrequency.MONTHLY,repository.findById(second.getId()).orElseThrow().getPlan());
        assertThrows(IllegalStateException.class,()->subscriptions.handle(new UpdateSubscriptionCommand(first.getId(),u,PlanFrequency.WEEKLY,1,SubscriptionStatus.ACTIVE,new BigDecimal("9"),v2)));
    }
    @Test void bindsLegacySubscriptionToAnExplicitPlate() {
        var u=user(AccountType.PERSONAL);var v=vehicle(u,1);
        var legacy=repository.save(new com.blip.fleetproof.platform.subscriptionManagement.domain.model.aggregates.Subscription(new CreateSubscriptionCommand(u,PlanFrequency.MONTHLY,1,SubscriptionStatus.ACTIVE,new BigDecimal("25"),null)));
        var bound=subscriptions.handle(new UpdateSubscriptionCommand(legacy.getId(),u,PlanFrequency.MONTHLY,1,SubscriptionStatus.ACTIVE,new BigDecimal("25"),v)).orElseThrow();
        assertEquals(v,bound.getVehicleId());assertEquals(legacy.getId(),bound.getId());
    }
    @Test void requiresOwnPlatePlanAndGeneratesOnlyWhenDue() {
        var u=user(AccountType.PERSONAL);var v=vehicle(u,1);
        assertThrows(RuntimeException.class,()->monitoring.handle(new CreateMonitoringCommand(u,v,null,null)));
        subscriptions.handle(command(u,v,PlanFrequency.WEEKLY,"9"));
        var m=monitoring.handle(new CreateMonitoringCommand(u,v,null,null));
        var now=Instant.parse("2026-11-30T12:00:00Z");
        assertTrue(worker.run(m.getId(),u,now));
        assertFalse(worker.run(m.getId(),u,now.plusSeconds(6*86400)));
        assertTrue(worker.run(m.getId(),u,now.plusSeconds(7*86400)));
        assertEquals(2,reports.findAll(u,v).size());
    }
    @Test void independentFrequenciesAndPauseAreRespected() {
        var u=user(AccountType.PERSONAL);var weekly=vehicle(u,1);var monthly=vehicle(u,2);
        subscriptions.handle(command(u,weekly,PlanFrequency.WEEKLY,"9"));
        subscriptions.handle(command(u,monthly,PlanFrequency.MONTHLY,"25"));
        var w=monitoring.handle(new CreateMonitoringCommand(u,weekly,null,null));
        var m=monitoring.handle(new CreateMonitoringCommand(u,monthly,null,null));
        var now=Instant.parse("2026-11-30T12:00:00Z");
        assertTrue(worker.run(w.getId(),u,now));assertTrue(worker.run(m.getId(),u,now));
        assertTrue(worker.run(w.getId(),u,now.plusSeconds(7*86400)));
        assertFalse(worker.run(m.getId(),u,now.plusSeconds(7*86400)));
        monitoring.handle(new com.blip.fleetproof.platform.vehicleMonitoring.domain.model.commands.UpdateMonitoringCommand(w.getId(),u,weekly,com.blip.fleetproof.platform.vehicleMonitoring.domain.model.valueobjects.MonitoringStatus.PAUSED,null));
        assertFalse(worker.run(w.getId(),u,now.plusSeconds(30*86400)));
    }
    @Test void calendarCadenceHandlesMonthEndsAndLeapYears() {
        assertEquals(Instant.parse("2027-02-28T12:00:00Z"),ReportCadence.next(Instant.parse("2027-01-31T12:00:00Z"),PlanFrequency.MONTHLY));
        assertEquals(Instant.parse("2029-02-28T12:00:00Z"),ReportCadence.next(Instant.parse("2028-02-29T12:00:00Z"),PlanFrequency.ANNUAL));
    }
}
