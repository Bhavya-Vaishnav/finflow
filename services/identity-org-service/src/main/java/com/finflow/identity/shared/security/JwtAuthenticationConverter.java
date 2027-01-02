package com.finflow.identity.shared.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

/** Converts a validated RS256 JWT into an Authentication holding AuthenticatedPrincipal and permissions. */
public class JwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    public static final String ORG_CLAIM = "org";
    public static final String ROLES_CLAIM = "roles";

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID userId = parseUuidClaim(jwt.getSubject(), "sub");
        UUID organizationId = parseUuidClaim(jwt.getClaimAsString(ORG_CLAIM), ORG_CLAIM);
        String tokenId = jwt.getId();
        if (tokenId == null || tokenId.isBlank()) {
            throw new InvalidBearerTokenException("Missing jti claim");
        }
        Set<Role> roles = parseRoles(jwt.getClaim(ROLES_CLAIM));
        AuthenticatedPrincipal principal = new AuthenticatedPrincipal(userId, organizationId, roles, tokenId);

        List<GrantedAuthority> authorities = new ArrayList<>();
        for (Role role : roles) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        }
        for (Permission permission : RolePermissionMatrix.permissionsFor(roles)) {
            authorities.add(new SimpleGrantedAuthority(permission.name()));
        }
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities);
    }

    private static UUID parseUuidClaim(String raw, String claimName) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidBearerTokenException("Missing " + claimName + " claim");
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new InvalidBearerTokenException("Invalid " + claimName + " claim");
        }
    }

    private static Set<Role> parseRoles(Object claim) {
        if (!(claim instanceof Collection<?> values) || values.isEmpty()) {
            throw new InvalidBearerTokenException("Missing or empty roles claim");
        }
        EnumSet<Role> roles = EnumSet.noneOf(Role.class);
        for (Object value : values) {
            if (!(value instanceof String roleName)) {
                throw new InvalidBearerTokenException("Invalid role entry");
            }
            try {
                roles.add(Role.valueOf(roleName));
            } catch (IllegalArgumentException ex) {
                throw new InvalidBearerTokenException("Unknown role in token");
            }
        }
        return roles;
    }
}
