package com.mcp.security;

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
 * Verifies HS256/HS384/HS512 JWT tokens inside CityReporter-MCP-Server before dispatching
 * authenticated tool calls to CityReporter-Backend.
 */
@Component
public class McpJwtVerifier {

    private final byte[] secretBytes;
    private final ObjectMapper objectMapper;
    private final boolean enforceJwt;

    public McpJwtVerifier(
            @Value("${app.jwt.secret:9a3f2c4e8b1d6f0a5c7e2b4d8a1c3e5f7a9b0c2d4e6f8a1b3c5d7e9f0a2b4c6e}") String jwtSecret,
            ObjectMapper objectMapper,
            @Value("${mcp.auth.enforce-jwt:true}") boolean enforceJwt) {
        this.secretBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
        this.enforceJwt = enforceJwt;
    }

    public VerifiedClaims requireValidToken(String rawTokenOrBearer, Set<String> allowedRoles) {
        if (!enforceJwt) {
            return null;
        }
        if (rawTokenOrBearer == null || rawTokenOrBearer.isBlank()) {
            throw new SecurityException("Authentication token is required");
        }
        String token = rawTokenOrBearer.trim();
        if (token.regionMatches(true, 0, "Bearer ", 0, 7)) {
            token = token.substring(7).trim();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new SecurityException("Invalid JWT token format");
        }

        try {
            byte[] headerBytes = Base64.getUrlDecoder().decode(parts[0]);
            JsonNode header = objectMapper.readTree(headerBytes);
            String alg = header.path("alg").asText("");
            String jcaAlg = switch (alg) {
                case "HS256" -> "HmacSHA256";
                case "HS384" -> "HmacSHA384";
                case "HS512" -> "HmacSHA512";
                default -> throw new SecurityException("Unsupported JWT algorithm: " + alg);
            };

            Mac mac = Mac.getInstance(jcaAlg);
            mac.init(new SecretKeySpec(secretBytes, jcaAlg));
            byte[] expectedSig = mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
            byte[] actualSig = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                throw new SecurityException("Invalid JWT signature");
            }

            byte[] payloadBytes = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode claims = objectMapper.readTree(payloadBytes);

            if (!claims.hasNonNull("exp") || claims.get("exp").asLong(0L) <= Instant.now().getEpochSecond()) {
                throw new SecurityException("JWT token has expired");
            }
            if (!claims.hasNonNull("sub")) {
                throw new SecurityException("JWT subject missing");
            }

            Long userId = Long.parseLong(claims.get("sub").asText());
            String role = claims.hasNonNull("role") ? claims.get("role").asText() : "ROLE_RESIDENT";

            if (allowedRoles != null && !allowedRoles.isEmpty() && !allowedRoles.contains(role.toUpperCase())) {
                throw new SecurityException("Forbidden: required role " + allowedRoles + " but token has " + role);
            }

            return new VerifiedClaims(token, userId, role);
        } catch (SecurityException e) {
            throw e;
        } catch (Exception e) {
            throw new SecurityException("JWT verification failed: " + e.getMessage());
        }
    }

    public record VerifiedClaims(String rawToken, Long userId, String role) {}
}
