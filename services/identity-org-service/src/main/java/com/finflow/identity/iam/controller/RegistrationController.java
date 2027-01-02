package com.finflow.identity.iam.controller;

import java.net.URI;

import com.finflow.identity.iam.dto.RegisterOrganizationCommand;
import com.finflow.identity.iam.dto.RegisterOrganizationRequest;
import com.finflow.identity.iam.dto.RegisterOrganizationResponse;
import com.finflow.identity.iam.dto.RegisterOrganizationResult;
import com.finflow.identity.iam.service.RegistrationService;
import com.finflow.identity.shared.security.PublicEndpoint;
import com.finflow.identity.shared.web.ClientRequestContext;
import com.finflow.identity.shared.web.EtagSupport;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public organization registration endpoint (SRS Section 4.3, FR-ORG-001). */
@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
public class RegistrationController {

    private final RegistrationService registrationService;

    @PostMapping
    @PublicEndpoint
    public ResponseEntity<RegisterOrganizationResponse> register(
            @Valid @RequestBody RegisterOrganizationRequest request) {
        ClientRequestContext ctx = ClientRequestContext.current();
        RegisterOrganizationResult result = registrationService.registerOrganization(
                new RegisterOrganizationCommand(
                        request.legalName(),
                        request.tradeName(),
                        request.pan(),
                        request.gstin(),
                        request.address(),
                        request.stateCode(),
                        request.contactEmail(),
                        request.contactPhone(),
                        request.ownerFullName(),
                        request.ownerEmail(),
                        request.password(),
                        ctx.correlationId(),
                        ctx.clientIp(),
                        ctx.userAgent()));
        return ResponseEntity.created(URI.create("/api/v1/organization"))
                .eTag(EtagSupport.format(result.version()))
                .body(RegisterOrganizationResponse.from(result));
    }
}
