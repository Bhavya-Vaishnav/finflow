package com.finflow.identity.iam.repository;

import java.util.Optional;
import java.util.UUID;

import com.finflow.identity.iam.entity.AppUserEntity;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Calls V4 SECURITY DEFINER functions (ADR 0014) to resolve tenant id before RLS-scoped reads. */
public interface PreLoginLookupRepository extends Repository<AppUserEntity, UUID> {

    @NativeQuery("SELECT organization_id AS organizationId, user_id AS userId FROM find_user_by_email(:email)")
    Optional<TenantUserProjection> findUserByEmail(@Param("email") String email);

    @NativeQuery("SELECT organization_id AS organizationId, user_id AS userId FROM find_user_by_one_time_token(:tokenHash)")
    Optional<TenantUserProjection> findUserByOneTimeTokenHash(@Param("tokenHash") byte[] tokenHash);
}
