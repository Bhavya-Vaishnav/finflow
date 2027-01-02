package com.finflow.identity.organization.service;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.finflow.identity.audit.dto.AuditRecordCommand;
import com.finflow.identity.audit.service.AuditLogService;
import com.finflow.identity.organization.dto.RegisterOrganizationData;
import com.finflow.identity.organization.dto.RegisteredOrganizationView;
import com.finflow.identity.organization.entity.BranchEntity;
import com.finflow.identity.organization.entity.BranchStatus;
import com.finflow.identity.organization.entity.OrganizationEntity;
import com.finflow.identity.organization.repository.BranchRepository;
import com.finflow.identity.organization.repository.OrganizationRepository;
import com.finflow.identity.shared.outbox.OutboxEventWriter;
import com.finflow.identity.shared.security.Role;
import com.finflow.identity.shared.tenant.TenantTransactionExecutor;
import com.finflow.identity.shared.validation.ValidationRules;
import com.finflow.identity.shared.web.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Creates an organization and its active head-office branch atomically inside the caller's
 * tenant transaction, along with audit and OrganizationRegistered outbox records (FR-ORG-001).
 */
@Service
@RequiredArgsConstructor
public class OrganizationProvisioningService {

    private static final String HEAD_OFFICE_CODE = "HO";
    private static final String HEAD_OFFICE_NAME = "Head Office";

    private final OrganizationRepository organizationRepository;
    private final BranchRepository branchRepository;
    private final AuditLogService auditLogService;
    private final OutboxEventWriter outboxEventWriter;
    private final TenantTransactionExecutor tenantTx;
    private final Clock clock;

    public RegisteredOrganizationView createOrganizationWithHeadOffice(RegisterOrganizationData data) {
        Objects.requireNonNull(data, "data must not be null");
        requireActiveTenantTransaction(data.organizationId());

        String legalName = data.legalName().trim();
        String tradeName = OrganizationValidator.normalizeOptionalText(data.tradeName());
        String stateCode = OrganizationValidator.normalizeRequiredCode(data.stateCode());
        String pan = OrganizationValidator.validatePan(data.pan());
        String gstin = OrganizationValidator.validateOrganizationGstin(data.gstin(), stateCode, pan);
        String address = data.address().trim();
        String contactEmail = OrganizationValidator.normalizeOptionalText(data.contactEmail());
        String contactPhone = OrganizationValidator.normalizeOptionalText(data.contactPhone());

        Instant now = clock.instant();
        UUID headOfficeId = UUID.randomUUID();

        // Flush organization with defaultBranchId=null first to satisfy the circular FK with branch.
        OrganizationEntity organization = OrganizationEntity.create(
                data.organizationId(),
                legalName,
                tradeName,
                pan,
                gstin,
                address,
                stateCode,
                contactEmail,
                contactPhone,
                ValidationRules.DEFAULT_FISCAL_YEAR_START_MONTH,
                ValidationRules.BASE_CURRENCY,
                ValidationRules.DEFAULT_TIME_ZONE,
                ValidationRules.DEFAULT_LOCALE,
                data.ownerUserId(),
                now);
        organizationRepository.saveAndFlush(organization);

        BranchEntity headOffice = BranchEntity.createHeadOffice(
                headOfficeId,
                data.organizationId(),
                HEAD_OFFICE_CODE,
                HEAD_OFFICE_NAME,
                address,
                gstin,
                data.ownerUserId(),
                now);
        assertHeadOfficeInvariant(organization, headOffice);
        branchRepository.saveAndFlush(headOffice);

        int updated = organizationRepository.setInitialDefaultBranch(data.organizationId(), headOfficeId);
        if (updated != 1) {
            throw new IllegalStateException("Expected 1 organization row when setting default branch");
        }

        auditLogService.record(new AuditRecordCommand(
                organization.getId(),
                data.ownerUserId(),
                List.of(Role.ORG_OWNER.name()),
                null,
                data.clientIp(),
                data.userAgent(),
                "ORGANIZATION_REGISTERED",
                "ORGANIZATION",
                organization.getId(),
                "SUCCESS",
                null,
                buildAuditAfterValues(organization, headOffice),
                data.correlationId(),
                null));

        outboxEventWriter.write(
                organization.getId(),
                "Organization",
                organization.getId(),
                "OrganizationRegistered",
                1,
                buildOutboxPayload(organization, headOffice),
                data.correlationId(),
                data.correlationId());

        return new RegisteredOrganizationView(
                organization.getId(),
                organization.getLegalName(),
                organization.getTradeName(),
                organization.getStateCode(),
                organization.getFiscalYearStartMonth(),
                organization.getBaseCurrency(),
                organization.getTimeZone(),
                organization.getLocale(),
                headOffice.getId(),
                headOffice.getCode(),
                0L);
    }

    static void assertHeadOfficeInvariant(OrganizationEntity org, BranchEntity headOffice) {
        Objects.requireNonNull(org, "organization must not be null");
        Objects.requireNonNull(headOffice, "headOffice branch must not be null");
        if (!headOffice.isHeadOffice()
                || headOffice.getStatus() != BranchStatus.ACTIVE
                || !org.getId().equals(headOffice.getOrganizationId())) {
            throw new IllegalStateException(
                    "Registration must create an ACTIVE head-office branch belonging to the organization");
        }
    }

    private void requireActiveTenantTransaction(UUID organizationId) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !Objects.equals(organizationId, tenantTx.currentTenant())) {
            throw new IllegalStateException(
                    "Organization provisioning must execute inside the organization's active tenant transaction");
        }
    }

    private static Map<String, Object> buildAuditAfterValues(OrganizationEntity org, BranchEntity headOffice) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("legalName", org.getLegalName());
        if (org.getTradeName() != null) {
            values.put("tradeName", org.getTradeName());
        }
        values.put("stateCode", org.getStateCode());
        values.put("fiscalYearStartMonth", org.getFiscalYearStartMonth());
        values.put("baseCurrency", org.getBaseCurrency());
        values.put("timeZone", org.getTimeZone());
        values.put("locale", org.getLocale());
        values.put("headOfficeBranchId", headOffice.getId());
        values.put("headOfficeCode", headOffice.getCode());
        if (org.getContactEmail() != null) {
            values.put("contactEmail", PiiMasker.maskEmail(org.getContactEmail()));
        }
        if (org.getContactPhone() != null) {
            values.put("contactPhone", PiiMasker.maskPhone(org.getContactPhone()));
        }
        return values;
    }

    private static Map<String, Object> buildOutboxPayload(OrganizationEntity org, BranchEntity headOffice) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("organizationId", org.getId());
        payload.put("legalName", org.getLegalName());
        if (org.getTradeName() != null) {
            payload.put("tradeName", org.getTradeName());
        }
        payload.put("stateCode", org.getStateCode());
        payload.put("fiscalYearStartMonth", org.getFiscalYearStartMonth());
        payload.put("baseCurrency", org.getBaseCurrency());
        payload.put("timeZone", org.getTimeZone());
        payload.put("locale", org.getLocale());
        payload.put("headOfficeBranchId", headOffice.getId());
        payload.put("headOfficeCode", headOffice.getCode());
        payload.put("version", 0L);
        return payload;
    }
}
