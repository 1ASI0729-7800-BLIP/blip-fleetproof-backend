package com.blip.fleetproof.platform.subscriptionManagement.application.internal.commandservices;

import com.blip.fleetproof.platform.subscriptionManagement.domain.model.aggregates.Subscription;
import com.blip.fleetproof.platform.subscriptionManagement.domain.model.commands.CreateSubscriptionCommand;
import com.blip.fleetproof.platform.subscriptionManagement.domain.model.commands.UpdateSubscriptionCommand;
import com.blip.fleetproof.platform.subscriptionManagement.domain.model.valueobjects.SubscriptionPricing;
import com.blip.fleetproof.platform.subscriptionManagement.domain.repositories.SubscriptionRepository;
import com.blip.fleetproof.platform.subscriptionManagement.domain.services.SubscriptionCommandService;
import com.blip.fleetproof.platform.userManagement.domain.model.valueobjects.AccountType;
import com.blip.fleetproof.platform.userManagement.infrastructure.persistence.jpa.repositories.UserJpaRepository;
import com.blip.fleetproof.platform.vehicleinformation.application.internal.VehicleApplicationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.Optional;

@Service
public class SubscriptionCommandServiceImpl implements SubscriptionCommandService {
    private final SubscriptionRepository subscriptions;
    private final VehicleApplicationService vehicles;
    private final UserJpaRepository users;
    public SubscriptionCommandServiceImpl(SubscriptionRepository subscriptions,
            VehicleApplicationService vehicles, UserJpaRepository users) {
        this.subscriptions = subscriptions; this.vehicles = vehicles; this.users = users;
    }
    private void validate(Long userId, Long vehicleId, com.blip.fleetproof.platform.subscriptionManagement.domain.model.valueobjects.PlanFrequency plan, BigDecimal amount) {
        var user = users.lockForSubscription(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (vehicleId == null || !vehicles.findById(vehicleId).getUserId().equals(userId))
            throw new IllegalArgumentException("Choose a vehicle belonging to this account");
        var expected = SubscriptionPricing.amount(plan, user.toDomain().getAccountType() == AccountType.COMPANY, vehicles.findAll(userId).size());
        if (amount == null || amount.compareTo(expected) != 0)
            throw new IllegalArgumentException("The per-plate price changed; reload the subscription quote");
    }
    @Override @Transactional
    public Subscription handle(CreateSubscriptionCommand command) {
        validate(command.userId(), command.vehicleId(), command.plan(), command.amount());
        if (command.vehicleLimit() == null || command.vehicleLimit() != 1)
            throw new IllegalArgumentException("Each subscription covers exactly one plate");
        if (subscriptions.findAllByUserId(command.userId()).stream().anyMatch(s -> command.vehicleId().equals(s.getVehicleId())))
            throw new IllegalStateException("This plate already has a subscription; update its plan instead");
        return subscriptions.save(new Subscription(command));
    }
    @Override @Transactional
    public Optional<Subscription> handle(UpdateSubscriptionCommand command) {
        return subscriptions.findById(command.subscriptionId()).map(subscription -> {
            if (command.userId() == null || !subscription.getUserId().equals(command.userId()))
                throw new IllegalArgumentException("A subscription cannot be transferred to another user");
            validate(subscription.getUserId(), command.vehicleId(), command.plan(), command.amount());
            if (command.vehicleLimit() == null || command.vehicleLimit() != 1)
                throw new IllegalArgumentException("Each subscription covers exactly one plate");
            if (subscriptions.findAllByUserId(command.userId()).stream().anyMatch(s -> !s.getId().equals(subscription.getId()) && command.vehicleId().equals(s.getVehicleId())))
                throw new IllegalStateException("This plate already has a subscription");
            return subscriptions.save(subscription.update(command));
        });
    }
}
