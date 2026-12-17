# Package `com.cityreporter.ai.config`

## Overview
The `com.cityreporter.ai.config` package provides foundational configuration beans, domain constants, geographic boundaries, and cross-origin resource sharing policies for the AI service.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`AppConfig`](./AppConfig.md) | `@Configuration` | Declares core Spring beans including custom Jackson `ObjectMapper` and timed-out `RestClient` instances. |
| [`BengaluruGeography`](./BengaluruGeography.md) | Utility Class | Encapsulates official BBMP geographic boundaries (Lat 12.75–13.20, Lon 77.40–77.85), 16 protected lake water bodies with radii, landmark coordinate lookups, and the Haversine great-circle distance algorithm. |
| [`CorsConfig`](./CorsConfig.md) | `@Configuration` | Configures the `CorsFilter` allowing secure cross-origin communication between the frontend React UI (port 5173) and the AI service (port 8085). |

---

## Configuration Relationships
```mermaid
flowchart TD
    AppConfig -->|Provides| ObjectMapper[Jackson ObjectMapper]
    AppConfig -->|Provides| BackendRestClient[backendRestClient]
    AppConfig -->|Provides| GeneralRestClient[generalRestClient]

    CorsConfig -->|Registers| CorsFilter[CorsFilter on /**]

    BengaluruGeography -->|Boundaries & Lakes| LangGraph[CivicLangGraphOrchestrator]
    BengaluruGeography -->|Landmarks & Distances| Geocoding[GeocodingService]
```
