package com.hamedsobat.carrental.security;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/** Identity derived exclusively from the validated bearer token. */
public record AuthenticatedUser(String id, String name, boolean operator) {
    public static AuthenticatedUser fromJwt(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        String name = jwt.getClaimAsString("name");
        return new AuthenticatedUser(jwt.getSubject(), name == null ? jwt.getSubject() : name,
                roles != null && roles.contains("OPERATOR"));
    }
}
