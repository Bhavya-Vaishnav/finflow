package com.finflow.identity.organization.service;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import com.finflow.identity.organization.entity.BranchEntity;
import com.finflow.identity.organization.entity.OrganizationEntity;
import org.junit.jupiter.api.Test;

class OrganizationHeadOfficeInvariantTest {

    @Test
    void acceptsActiveHeadOfficeMatchingOrganization() {
        UUID orgId = UUID.randomUUID();
        Instant now = Instant.now();
        OrganizationEntity org = OrganizationEntity.create(
                orgId, "FinFlow Pvt Ltd", null, null, null, "Ahmedabad", "24",
                null, null, (short) 4, "INR", "Asia/Kolkata", "en-IN", UUID.randomUUID(), now);
        BranchEntity headOffice = BranchEntity.createHeadOffice(
                UUID.randomUUID(), orgId, "HO", "Head Office", "Ahmedabad", null, UUID.randomUUID(), now);

        assertThatNoException().isThrownBy(() -> OrganizationProvisioningService.assertHeadOfficeInvariant(org, headOffice));
    }

    @Test
    void rejectsNullOrForeignOrganizationBranch() {
        UUID orgId = UUID.randomUUID();
        Instant now = Instant.now();
        OrganizationEntity org = OrganizationEntity.create(
                orgId, "FinFlow Pvt Ltd", null, null, null, "Ahmedabad", "24",
                null, null, (short) 4, "INR", "Asia/Kolkata", "en-IN", UUID.randomUUID(), now);
        BranchEntity foreign = BranchEntity.createHeadOffice(
                UUID.randomUUID(), UUID.randomUUID(), "HO", "Head Office", "Ahmedabad", null, UUID.randomUUID(), now);

        assertThatThrownBy(() -> OrganizationProvisioningService.assertHeadOfficeInvariant(org, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> OrganizationProvisioningService.assertHeadOfficeInvariant(org, foreign))
                .isInstanceOf(IllegalStateException.class);
    }
}
