package com.finflow.identity.iam.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.finflow.identity.audit.dto.AuditRecordCommand;
import com.finflow.identity.audit.service.AuditLogService;
import com.finflow.identity.iam.dto.RegisterOrganizationCommand;
import com.finflow.identity.iam.dto.RegisterOrganizationResult;
import com.finflow.identity.iam.entity.AppUserEntity;
import com.finflow.identity.iam.entity.OneTimeTokenEntity;
import com.finflow.identity.iam.entity.OneTimeTokenPurpose;
import com.finflow.identity.iam.entity.UserRoleEntity;
import com.finflow.identity.iam.entity.UserStatus;
import com.finflow.identity.iam.repository.OneTimeTokenRepository;
import com.finflow.identity.iam.repository.UserRepository;
import com.finflow.identity.iam.repository.UserRoleRepository;
import com.finflow.identity.organization.dto.RegisterOrganizationData;
import com.finflow.identity.organization.dto.RegisteredOrganizationView;
import com.finflow.identity.organization.service.OrganizationProvisioningService;
import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import com.finflow.identity.shared.outbox.OutboxEventWriter;
import com.finflow.identity.shared.security.Role;
import com.finflow.identity.shared.tenant.TenantTransactionExecutor;
import com.finflow.identity.shared.web.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Registers a new organization, its active head-office branch, unverified ORG_OWNER account,
 * verification token hash, audit rows, and outbox events in one database transaction (FR-ORG-001).
 */
@Service
@RequiredArgsConstructor
public class RegistrationService {

    static final Duration EMAIL_VERIFICATION_TTL = Duration.ofHours(24);

    private final OrganizationProvisioningService organizationProvisioningService;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final OneTimeTokenRepository oneTimeTokenRepository;
    private final AuditLogService auditLogService;
    private final OutboxEventWriter outboxEventWriter;
    private final PasswordPolicy passwordPolicy;
    private final PasswordEncoder passwordEncoder;
    private final TokenGenerator tokenGenerator;
    private final NotificationPort notificationPort;
    private final TenantTransactionExecutor tenantTx;
    private final Clock clock;

    public RegisterOrganizationResult registerOrganization(RegisterOrganizationCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        String normalizedEmail = command.ownerEmail().trim().toLowerCase(Locale.ROOT);
        String ownerFullName = command.ownerFullName().trim();

        passwordPolicy.validate(command.password(), normalizedEmail);
        // Hash outside the DB transaction so Hikari connections are not held during BCrypt work.
        String passwordHash = passwordEncoder.encode(command.password());

        UUID organizationId = UUID.randomUUID();
        UUID ownerUserId = UUID.randomUUID();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(EMAIL_VERIFICATION_TTL);
        SecureToken verificationToken = tokenGenerator.generate();

        RegisteredOrganizationView orgView = tenantTx.inTenant(organizationId, () -> {
            RegisteredOrganizationView createdOrg = organizationProvisioningService.createOrganizationWithHeadOffice(
                    new RegisterOrganizationData(
                            organizationId,
                            ownerUserId,
                            command.legalName(),
                            command.tradeName(),
                            command.pan(),
                            command.gstin(),
                            command.address(),
                            command.stateCode(),
                            command.contactEmail(),
                            command.contactPhone(),
                            command.correlationId(),
                            command.clientIp(),
                            command.userAgent()));

            AppUserEntity owner = AppUserEntity.createUnverifiedOwner(
                    ownerUserId,
                    organizationId,
                    normalizedEmail,
                    ownerFullName,
                    passwordHash,
                    createdOrg.headOfficeBranchId(),
                    now);

            try {
                userRepository.saveAndFlush(owner);
            } catch (DataIntegrityViolationException ex) {
                if (isEmailUniqueViolation(ex)) {
                    throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS,
                            "An account with this email already exists");
                }
                throw ex;
            }

            userRoleRepository.save(UserRoleEntity.assign(
                    organizationId, ownerUserId, Role.ORG_OWNER, ownerUserId, now));

            OneTimeTokenEntity tokenRow = OneTimeTokenEntity.create(
                    UUID.randomUUID(),
                    organizationId,
                    ownerUserId,
                    OneTimeTokenPurpose.EMAIL_VERIFICATION,
                    verificationToken.sha256Hash(),
                    expiresAt,
                    ownerUserId,
                    now);
            oneTimeTokenRepository.save(tokenRow);

            Map<String, Object> auditAfter = new LinkedHashMap<>();
            auditAfter.put("email", PiiMasker.maskEmail(normalizedEmail));
            auditAfter.put("status", UserStatus.UNVERIFIED.name());
            auditAfter.put("roles", List.of(Role.ORG_OWNER.name()));
            auditAfter.put("branchId", createdOrg.headOfficeBranchId());

            auditLogService.record(new AuditRecordCommand(
                    organizationId,
                    ownerUserId,
                    List.of(Role.ORG_OWNER.name()),
                    null,
                    command.clientIp(),
                    command.userAgent(),
                    "USER_CREATED",
                    "USER",
                    ownerUserId,
                    "SUCCESS",
                    null,
                    auditAfter,
                    command.correlationId(),
                    null));

            Map<String, Object> userEventPayload = new LinkedHashMap<>();
            userEventPayload.put("userId", ownerUserId);
            userEventPayload.put("organizationId", organizationId);
            userEventPayload.put("status", UserStatus.UNVERIFIED.name());
            userEventPayload.put("roles", List.of(Role.ORG_OWNER.name()));
            userEventPayload.put("version", 0L);

            outboxEventWriter.write(
                    organizationId,
                    "User",
                    ownerUserId,
                    "UserCreated",
                    1,
                    userEventPayload,
                    command.correlationId(),
                    command.correlationId());

            return createdOrg;
        });

        // Dispatch notification only after the database transaction has committed.
        notificationPort.sendEmailVerification(normalizedEmail, ownerFullName, verificationToken.rawToken(), expiresAt);

        return new RegisterOrganizationResult(
                orgView.organizationId(),
                orgView.legalName(),
                orgView.tradeName(),
                orgView.stateCode(),
                orgView.fiscalYearStartMonth(),
                orgView.baseCurrency(),
                orgView.timeZone(),
                orgView.locale(),
                orgView.headOfficeBranchId(),
                orgView.headOfficeCode(),
                ownerUserId,
                UserStatus.UNVERIFIED.name(),
                expiresAt,
                orgView.version());
    }

    private static boolean isEmailUniqueViolation(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor.getMessage() != null && cursor.getMessage().contains("app_user_email")) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }
}
