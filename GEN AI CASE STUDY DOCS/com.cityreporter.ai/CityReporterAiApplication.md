# Class: `CityReporterAiApplication`

- **Package**: `com.cityreporter.ai`
- **Source File**: [`CityReporterAiApplication.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/CityReporterAiApplication.java)

---

## 1. Class Overview & Purpose
`CityReporterAiApplication` is the primary bootstrap class of the Spring Boot 4 microservice `cityreporter-ai-service`. It provides the JVM entry point (`main` method) to instantiate the Spring `ApplicationContext`, autowire beans, scan configurations, and initialize the embedded Tomcat web server (default port `8000`, with MCP peer at port `8085` and Core Backend at port `8082`).

This microservice acts as the intelligent AI agent layer of the Bengaluru Civic Resolution platform. It hosts:
- ReAct tool-calling state graphs using **LangGraph for Java** (`langgraph4j` + `LangGraphReactEngine`).
- Retrieval-Augmented Generation (RAG) using **Spring AI** and **Corporate OpenAI (`openai.gpt-4o`, `text-embedding-3-small`)**.
- Reverse geocoding and NGT lake buffer geofencing.
- Proximity duplicate interception via MCP (`CityReporter-MCP-Server`) and REST fallback.
- Role-restricted Citizen, Staff & Admin operations copilots with HS512/HS256 JWT verification.

---

## 2. Line-by-Line Code Breakdown

```java
1: package com.cityreporter.ai;
```
- **Line 1**: Declares the root package name `com.cityreporter.ai`. Any component, configuration, service, or controller located in this package or any of its sub-packages (`.agent`, `.client`, `.config`, `.controller`, `.dto`, `.graph`, `.guardrails`, `.rag`, `.security`, `.service`, `.state`) is automatically discovered by Spring's component scanning.

```java
3: import org.springframework.boot.SpringApplication;
4: import org.springframework.boot.autoconfigure.SpringBootApplication;
```
- **Line 3**: Imports `org.springframework.boot.SpringApplication`, the utility class used to launch and bootstrap the Spring application from a standard Java `main()` method.
- **Line 4**: Imports the `@SpringBootApplication` meta-annotation.

```java
6: @SpringBootApplication
7: public class CityReporterAiApplication {
```
- **Line 6**: `@SpringBootApplication` is a composite meta-annotation that encapsulates three critical Spring annotations:
  1. `@Configuration`: Tags the class as a source of bean definitions for the application context.
  2. `@EnableAutoConfiguration`: Tells Spring Boot to automatically configure beans based on classpath dependencies (e.g., configuring Jackson `ObjectMapper`, Tomcat HTTP server, Spring AI beans).
  3. `@ComponentScan`: Enables component scanning with default attributes, instructing Spring to scan for `@Component`, `@Service`, `@Repository`, and `@RestController` within the `com.cityreporter.ai` package hierarchy.
- **Line 7**: Declares the public class `CityReporterAiApplication`.

```java
9:     public static void main(String[] args) {
10:         SpringApplication.run(CityReporterAiApplication.class, args);
11:     }
12: }
```
- **Line 9**: Standard public static void `main` method, which is the starting execution entry point recognized by the JVM. It accepts `String[] args` from command line execution or Docker entrypoint scripts.
- **Line 10**: Calls `SpringApplication.run(CityReporterAiApplication.class, args)`:
  - Initializes `SpringApplication` instance.
  - Creates the appropriate `ApplicationContext` (specifically `AnnotationConfigServletWebServerApplicationContext`).
  - Scans and instantiates all singleton beans.
  - Executes `@PostConstruct` initialization methods (such as building the LangGraph StateGraph in `CivicLangGraphOrchestrator` and indexing the knowledge base in `CivicRagService`).
  - Starts the embedded web container listening on the configured HTTP port.
- **Line 11-12**: Method closing brace and class closing brace.
