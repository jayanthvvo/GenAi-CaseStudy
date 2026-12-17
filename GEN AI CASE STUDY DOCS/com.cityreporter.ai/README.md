# Package `com.cityreporter.ai`

## Overview
The `com.cityreporter.ai` package serves as the root application entry point for the **Bengaluru Civic Resolution Platform AI Service** (`cityreporter-ai-service`). It bootstraps the Spring Boot runtime environment, triggers automatic component scanning, initializes bean dependency injection, loads embedded configuration profiles, and starts the embedded HTTP web server on port `8085`.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CityReporterAiApplication`](./CityReporterAiApplication.md) | `@SpringBootApplication` Entry Point | Boots the Spring ApplicationContext, initializes the JVM process, and prepares all sub-packages for execution. |

---

## Architecture Role in GenAI Platform
```mermaid
flowchart TD
    JVM[Java Virtual Machine] --> App[CityReporterAiApplication.main]
    App --> SpringBoot[SpringApplication.run]
    SpringBoot --> ComponentScan[Component Scan com.cityreporter.ai.*]
    ComponentScan --> Config[com.cityreporter.ai.config]
    ComponentScan --> Client[com.cityreporter.ai.client]
    ComponentScan --> Controller[com.cityreporter.ai.controller]
    ComponentScan --> Graph[com.cityreporter.ai.graph]
    ComponentScan --> Guardrails[com.cityreporter.ai.guardrails]
    ComponentScan --> Rag[com.cityreporter.ai.rag]
    ComponentScan --> Service[com.cityreporter.ai.service]
    ComponentScan --> State[com.cityreporter.ai.state]
```
