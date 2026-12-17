# Class: `AppConfig`

- **Package**: `com.cityreporter.ai.config`
- **Source File**: [`AppConfig.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/config/AppConfig.java)

---

## 1. Class Overview & Purpose
`AppConfig` is a Spring `@Configuration` class responsible for defining shared application beans across the AI service. It provides:
1. A Jackson `ObjectMapper` configured to ignore unknown JSON properties gracefully.
2. A dedicated `RestClient` for communicating with the `CityReporter` core backend on port 8082 with connection/read timeouts.
3. A general-purpose `RestClient` for external web integrations (such as OpenStreetMap reverse geocoding and Gemini REST endpoints).

---

## 2. Line-by-Line Code Breakdown

```java
1: package com.cityreporter.ai.config;
2: 
3: import com.fasterxml.jackson.databind.DeserializationFeature;
4: import com.fasterxml.jackson.databind.ObjectMapper;
5: import org.springframework.beans.factory.annotation.Value;
6: import org.springframework.context.annotation.Bean;
7: import org.springframework.context.annotation.Configuration;
8: import org.springframework.http.client.JdkClientHttpRequestFactory;
9: import org.springframework.web.client.RestClient;
10: 
11: import java.time.Duration;
```
- **Lines 1-11**: Declares package name and imports necessary classes:
  - `DeserializationFeature` and `ObjectMapper` from Jackson for JSON manipulation.
  - `@Value`, `@Bean`, and `@Configuration` from Spring Framework.
  - `JdkClientHttpRequestFactory` from Spring HTTP client (uses Java 11+ standard HTTP Client).
  - `RestClient` from Spring Web.
  - `Duration` from `java.time` for timeout definitions.

```java
13: @Configuration
14: public class AppConfig {
15: 
16:     @Value("${cityreporter.backend.url:http://localhost:8082}")
17:     private String backendUrl;
```
- **Line 13**: `@Configuration` indicates that this class contains `@Bean` factory methods that the Spring container will process during application startup.
- **Line 14**: Declares the public class `AppConfig`.
- **Lines 16-17**: `@Value("${cityreporter.backend.url:http://localhost:8082}")` injects the backend URL from the environment or properties, defaulting to `http://localhost:8082`.

```java
19:     @Bean
20:     public ObjectMapper objectMapper() {
21:         ObjectMapper mapper = new ObjectMapper();
22:         mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
23:         return mapper;
24:     }
```
- **Line 19**: `@Bean` marks `objectMapper()` as a factory method that produces a bean managed by Spring.
- **Line 21**: Instantiates a standard `ObjectMapper`.
- **Line 22**: Configures `FAIL_ON_UNKNOWN_PROPERTIES` to `false`. This prevents deserialization failures when the core backend or Gemini API introduces additional fields in their JSON responses that are not explicitly defined in local DTOs.
- **Line 23**: Returns the configured `ObjectMapper`.

```java
26:     @Bean
27:     public RestClient backendRestClient() {
28:         JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
29:         factory.setReadTimeout(Duration.ofSeconds(20));
30: 
31:         return RestClient.builder()
32:                 .baseUrl(backendUrl)
33:                 .requestFactory(factory)
34:                 .build();
35:     }
```
- **Line 26**: Registers a bean named `backendRestClient`.
- **Line 28**: Uses `JdkClientHttpRequestFactory`, which leverages Java's native `HttpClient` for performance and low resource overhead.
- **Line 29**: Sets a read timeout of 20 seconds (`Duration.ofSeconds(20)`) to prevent agent worker threads from hanging if the backend takes longer to process complex SQL queries.
- **Lines 31-34**: Builds the `RestClient` with `baseUrl(backendUrl)` and the custom request factory.

```java
37:     @Bean
38:     public RestClient generalRestClient() {
39:         JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
40:         factory.setReadTimeout(Duration.ofSeconds(20));
41: 
42:         return RestClient.builder()
43:                 .requestFactory(factory)
44:                 .build();
45:     }
46: }
```
- **Line 37-45**: Registers `generalRestClient` bean. Unlike `backendRestClient`, it does not bind a fixed `baseUrl`, allowing consumers (like `GeocodingService` and `GeminiApiClient`) to supply dynamic, absolute URLs.
- **Line 46**: Class closing brace.
