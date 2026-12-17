# Class: `CorsConfig`

- **Package**: `com.cityreporter.ai.config`
- **Source File**: [`CorsConfig.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/config/CorsConfig.java)

---

## Overview & Purpose
`CorsConfig` defines the Cross-Origin Resource Sharing (CORS) filter for `cityreporter-ai-service` (port `8000`). Allowed origins are strictly configured via `${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173,http://localhost:8082}` rather than a wildcard `*`, supporting credentialed requests from the local Vite frontend (`http://localhost:5173`) and backend (`http://localhost:8082`) while enforcing explicit allowed methods and headers (`Authorization`, `Content-Type`, `X-Requested-With`, `Accept`, `Origin`).
