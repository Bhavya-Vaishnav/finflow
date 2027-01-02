package com.finflow.identity.organization.repository;

import java.util.UUID;

import com.finflow.identity.organization.entity.OrganizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationRepository extends JpaRepository<OrganizationEntity, UUID> {

    /** Links the initial head-office branch without bumping version past 0 (circular FK bootstrap). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE OrganizationEntity o SET o.defaultBranchId = :branchId WHERE o.id = :orgId")
    int setInitialDefaultBranch(@Param("orgId") UUID organizationId, @Param("branchId") UUID branchId);
}
