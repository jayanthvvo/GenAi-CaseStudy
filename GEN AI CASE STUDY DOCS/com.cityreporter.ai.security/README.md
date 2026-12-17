# Package: `com.cityreporter.ai.security`

Zero-trust cryptographic JWT validation layer for `cityreporter-ai-service`.

## Classes
* [`JwtTokenVerifier.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/security/JwtTokenVerifier.java): Verifies `HS256`/`HS384`/`HS512` HMAC JWT signatures in constant time using `${app.jwt.secret}`, rejects expired or missing-subject tokens, and extracts verified `userId`, `email`, `role`, `name`, and `departmentId` claims. Used by `CivicAgentController` to authenticate requests, enforce `ROLE_STAFF`/`ROLE_ADMIN` checks, bind `sessionStore` ownership, and prevent client JSON role/email spoofing.
