package com.finflow.identity.iam.adapter;

import java.time.Instant;

import com.finflow.identity.iam.service.NotificationPort;
import com.finflow.identity.shared.web.PiiMasker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * No-op notification adapter for M1.1. Explicitly records that emails are NOT sent
 * and never logs raw tokens, passwords, or unmasked email addresses.
 */
@Slf4j
@Component
public class NoOpNotificationAdapter implements NotificationPort {

    @Override
    public void sendEmailVerification(String recipientEmail, String recipientName, String rawToken, Instant expiresAt) {
        log.info("Notification skipped (no-op adapter): purpose=EMAIL_VERIFICATION recipient={} expiresAt={} outcome=NOT_SENT_NOOP_ADAPTER",
                PiiMasker.maskEmail(recipientEmail), expiresAt);
    }
}
