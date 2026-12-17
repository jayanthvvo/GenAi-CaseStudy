package com.cityreporter.ai.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Set;

/**
 * Cryptographic HMAC JWT verifier sharing the signing secret with CityReporter-Backend.
 * Validates HS256/HS384/HS512 signatures, token expiration, and extracts verified user claims.
 */
@Component
public class JwtTokenVerifier {

    private final byte[] secretBytes;
    private final ObjectMapper objectMapper;
    private final boolean enforceJwt;

    public JwtTokenVerifier(
            @Value("${app.jwt.secret:9a3f2c4e8b1d6f0a5c7e2b4d8a1c3e5f7a9b0c2d4e6f8a1b3c5d7e9f0a2b4c6e}") String jwtSecret,
            ObjectMapper objectMapper,
            @Value("${cityreporter.auth.enforce-jwt:true}") boolean enforceJwt) {
        this.secretBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
        this.enforceJwt = enforceJwt;
    }

    public boolean isEnforceJwt() {
        return enforceJwt;
    }

    public VerifiedClaims verify(String rawTokenOrHeader) {
        if (rawTokenOrHeader == null || rawTokenOrHeader.isBlank()) {
            throw new JwtVerificationException("Authentication token is required");
        }
        String token = rawTokenOrHeader.trim();
        if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
            token = token.substring(7).trim();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new JwtVerificationException("Invalid JWT format");
        }

        try {
            byte[] headerBytes = Base64.getUrlDecoder().decode(parts[0]);
            JsonNode header = objectMapper.readTree(headerBytes);
            String alg = header.path("alg").asText("");
            String jcaAlg = switch (alg) {
                case "HS256" -> "HmacSHA256";
                case "HS384" -> "HmacSHA384";
                case "HS512" -> "HmacSHA512";
                default -> throw new JwtVerificationException("Unsupported JWT algorithm: " + alg);
            };

            Mac mac = Mac.getInstance(jcaAlg);
            mac.init(new SecretKeySpec(secretBytes, jcaAlg));
            byte[] expectedSig = mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
            byte[] actualSig = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                throw new JwtVerificationException("Invalid JWT signature");
            }

            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode claims = objectMapper.readTree(payloadBytes);

            if (!claims.hasNonNull("exp") || claims.get("exp").asLong(0L) <= Instant.now().getEpochSecond()) {
                throw new JwtVerificationException("JWT token has expired");
            }

            Long userId = null;
            if (claims.hasNonNull("sub")) {
                userId = Long.parseLong(claims.get("sub").asText());
            }
            if (userId == null) {
                throw new JwtVerificationException("JWT subject missing");
            }

            String email = claims.hasNonNull("email") ? claims.get("email").asText() : null;
            String role = claims.hasNonNull("role") ? claims.get("role").asText() : "ROLE_RESIDENT";
            String name = claims.hasNonNull("name") ? claims.get("name").asText() : email;
            Long deptId = claims.hasNonNull("deptId") ? claims.get("deptId").asLong() : null;

            return new VerifiedClaims(token, userId, email, role, name, deptId);
        } catch (JwtVerificationException e) {
            throw e;
        } catch (Exception e) {
            throw new JwtVerificationException("JWT verification failed: " + e.getMessage());
        }
    }

    public boolean hasAnyRole(VerifiedClaims claims, Set<String> allowedRoles) {
        if (claims == null || claims.role() == null) {
            return false;
        }
        return allowedRoles.contains(claims.role().toUpperCase());
    }

    public record VerifiedClaims(
            String rawToken,
            Long userId,
            String email,
            String role,
            String name,
            Long departmentId) {
        public boolean isAdmin() {
            return "ROLE_ADMIN".equalsIgnoreCase(role);
        }
    }

    public static class JwtVerificationException extends RuntimeException {
        public JwtVerificationException(String message) {
            super(message);
        }
    }
}
