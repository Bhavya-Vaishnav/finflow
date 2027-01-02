package com.finflow.identity.iam.repository;

import java.util.Optional;
import java.util.UUID;

import com.finflow.identity.iam.entity.AppUserEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUserEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM AppUserEntity u WHERE u.id = :id")
    Optional<AppUserEntity> findByIdForUpdate(@Param("id") UUID id);
}
