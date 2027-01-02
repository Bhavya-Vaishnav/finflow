package com.finflow.identity.iam.service;

import java.time.Instant;

/** Outbound notification port for identity tokens; real email delivery is out of scope for M1.1. */
public interface NotificationPort {

    void sendEmailVerification(String recipientEmail, String recipientName, String rawToken, Instant expiresAt);
}
