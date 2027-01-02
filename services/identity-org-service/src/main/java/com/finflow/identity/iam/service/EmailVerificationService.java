package com.finflow.identity.iam.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.finflow.identity.audit.dto.AuditRecordCommand;
import com.finflow.identity.audit.service.AuditLogService;
import com.finflow.identity.iam.entity.AppUserEntity;
import com.finflow.identity.iam.entity.OneTimeTokenEntity;
import com.finflow.identity.iam.entity.OneTimeTokenPurpose;
import com.finflow.identity.iam.entity.UserStatus;
import com.finflow.identity.iam.repository.OneTimeTokenRepository;
import com.finflow.identity.iam.repository.PreLoginLookupRepository;
import com.finflow.identity.iam.repository.TenantUserProjection;
import com.finflow.identity.iam.repository.UserRepository;
import com.finflow.identity.shared.exception.ApiException;
import com.finflow.identity.shared.exception.ErrorCode;
import com.finflow.identity.shared.tenant.TenantTransactionExecutor;
import com.finflow.identity.shared.web.ClientRequestContext;
import com.finflow.identity.shared.web.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Handles single-use email verification and re-issuance for newly registered owners (FR-IDENTITY-002). */
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final PreLoginLookupRepository preLoginLookupRepository;
    private final OneTimeTokenRepository oneTimeTokenRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final TokenGenerator tokenGenerator;
    private final NotificationPort notificationPort;
    private final TenantTransactionExecutor tenantTx;
    private final Clock clock;

    public void verifyEmail(String rawToken, ClientRequestContext context) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidOrExpired();
        }
        byte[] tokenHash = tokenGenerator.hash(rawToken.trim());
        TenantUserProjection ref = tenantTx.withoutTenant(
                () -> preLoginLookupRepository.findUserByOneTimeTokenHash(tokenHash))
                .orElseThrow(EmailVerificationService::invalidOrExpired);

        Instant now = clock.instant();
        tenantTx.inTenantVoid(ref.getOrganizationId(), () -> {
            OneTimeTokenEntity token = oneTimeTokenRepository.findByTokenHashForUpdate(tokenHash)
                    .orElseThrow(EmailVerificationService::invalidOrExpired);
            if (token.getPurpose() != OneTimeTokenPurpose.EMAIL_VERIFICATION
                    || !token.getUserId().equals(ref.getUserId())
                    || !token.isUsableAt(now)) {
                throw invalidOrExpired();
            }
            AppUserEntity user = userRepository.findByIdForUpdate(ref.getUserId())
                    .orElseThrow(EmailVerificationService::invalidOrExpired);
            if (user.getStatus() != UserStatus.UNVERIFIED) {
                throw invalidOrExpired();
            }

            token.markUsed(now);
            user.activate(now);

            auditLogService.record(new AuditRecordCommand(
                    ref.getOrganizationId(),
                    user.getId(),
                    List.of(),
                    null,
                    context.clientIp(),
                    context.userAgent(),
                    "EMAIL_VERIFIED",
                    "USER",
                    user.getId(),
                    "SUCCESS",
                    Map.of("status", UserStatus.UNVERIFIED.name()),
                    Map.of("status", UserStatus.ACTIVE.name(), "email", PiiMasker.maskEmail(user.getEmail())),
                    context.correlationId(),
                    null));
        });
    }

    /**
     * Re-issues a verification token when an unverified account matches.
     * Rate limiting (3/hr per email) is deferred to M1.5 with Redis.
     */
    public void resendVerification(String rawEmail, ClientRequestContext context) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return;
        }
        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        Optional<TenantUserProjection> maybeRef = tenantTx.withoutTenant(
                () -> preLoginLookupRepository.findUserByEmail(normalizedEmail));
        if (maybeRef.isEmpty()) {
            return;
        }

        TenantUserProjection ref = maybeRef.get();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(RegistrationService.EMAIL_VERIFICATION_TTL);
        SecureToken newToken = tokenGenerator.generate();

        PendingVerificationNotification pending = tenantTx.inTenant(ref.getOrganizationId(), () -> {
            Optional<AppUserEntity> maybeUser = userRepository.findByIdForUpdate(ref.getUserId());
            if (maybeUser.isEmpty() || maybeUser.get().getStatus() != UserStatus.UNVERIFIED) {
                return null;
            }
            AppUserEntity user = maybeUser.get();
            oneTimeTokenRepository.invalidateUnused(user.getId(), OneTimeTokenPurpose.EMAIL_VERIFICATION, now);
            oneTimeTokenRepository.save(OneTimeTokenEntity.create(
                    UUID.randomUUID(),
                    ref.getOrganizationId(),
                    user.getId(),
                    OneTimeTokenPurpose.EMAIL_VERIFICATION,
                    newToken.sha256Hash(),
                    expiresAt,
                    user.getId(),
                    now));

            auditLogService.record(new AuditRecordCommand(
                    ref.getOrganizationId(),
                    user.getId(),
                    List.of(),
                    null,
                    context.clientIp(),
                    context.userAgent(),
                    "EMAIL_VERIFICATION_RESENT",
                    "USER",
                    user.getId(),
                    "SUCCESS",
                    null,
                    Map.of("email", PiiMasker.maskEmail(user.getEmail())),
                    context.correlationId(),
                    null));

            return new PendingVerificationNotification(
                    user.getEmail(), user.getFullName(), newToken.rawToken(), expiresAt);
        });

        if (pending != null) {
            notificationPort.sendEmailVerification(
                    pending.email(), pending.fullName(), pending.rawToken(), pending.expiresAt());
        }
    }

    private static ApiException invalidOrExpired() {
        return new ApiException(ErrorCode.TOKEN_INVALID_OR_EXPIRED,
                "Verification token is invalid or has expired");
    }

    private record PendingVerificationNotification(
            String email, String fullName, String rawToken, Instant expiresAt) {
    }
}
