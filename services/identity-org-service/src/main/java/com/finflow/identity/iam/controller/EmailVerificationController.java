package com.finflow.identity.iam.controller;

import com.finflow.identity.iam.dto.MessageResponse;
import com.finflow.identity.iam.dto.ResendVerificationRequest;
import com.finflow.identity.iam.dto.VerifyEmailRequest;
import com.finflow.identity.iam.dto.VerifyEmailResponse;
import com.finflow.identity.iam.service.EmailVerificationService;
import com.finflow.identity.shared.security.PublicEndpoint;
import com.finflow.identity.shared.web.ClientRequestContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public email verification endpoints (SRS Section 4.3, FR-IDENTITY-002). */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class EmailVerificationController {

    private static final String GENERIC_RESEND_MESSAGE =
            "If an unverified account exists for that email, a verification link will be issued.";

    private final EmailVerificationService emailVerificationService;

    @PostMapping("/verify-email")
    @PublicEndpoint
    public ResponseEntity<VerifyEmailResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.verifyEmail(request.token(), ClientRequestContext.current());
        return ResponseEntity.ok(new VerifyEmailResponse(true, "ACTIVE"));
    }

    @PostMapping("/verify-email/resend")
    @PublicEndpoint
    public ResponseEntity<MessageResponse> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        emailVerificationService.resendVerification(request.email(), ClientRequestContext.current());
        return ResponseEntity.accepted().body(new MessageResponse(GENERIC_RESEND_MESSAGE));
    }
}
