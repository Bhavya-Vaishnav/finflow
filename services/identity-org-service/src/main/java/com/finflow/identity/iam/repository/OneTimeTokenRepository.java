package com.finflow.identity.iam.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.finflow.identity.iam.entity.OneTimeTokenEntity;
import com.finflow.identity.iam.entity.OneTimeTokenPurpose;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OneTimeTokenRepository extends JpaRepository<OneTimeTokenEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OneTimeTokenEntity t WHERE t.tokenHash = :tokenHash")
    Optional<OneTimeTokenEntity> findByTokenHashForUpdate(@Param("tokenHash") byte[] tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OneTimeTokenEntity t
            SET t.usedAt = :usedAt, t.version = t.version + 1, t.updatedAt = :usedAt
            WHERE t.userId = :userId AND t.purpose = :purpose AND t.usedAt IS NULL
            """)
    int invalidateUnused(
            @Param("userId") UUID userId,
            @Param("purpose") OneTimeTokenPurpose purpose,
            @Param("usedAt") Instant usedAt);
}
