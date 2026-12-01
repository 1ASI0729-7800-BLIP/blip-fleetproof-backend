package com.blip.fleetproof.platform.userManagement.infrastructure.persistence.jpa.repositories;

import com.blip.fleetproof.platform.userManagement.infrastructure.persistence.jpa.entities.UserPersistenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserPersistenceEntity, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from UserPersistenceEntity u where u.id = :id")
    Optional<UserPersistenceEntity> lockForSubscription(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<UserPersistenceEntity> findByEmail(String email);
    boolean existsByEmail(String email);
}
