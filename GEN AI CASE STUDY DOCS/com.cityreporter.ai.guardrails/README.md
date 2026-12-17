# Package `com.cityreporter.ai.guardrails`

## Overview
The `com.cityreporter.ai.guardrails` package protects the municipal AI service from off-topic inquiries, prompt injections, and computational waste. It restricts the model's domain boundary to Bengaluru municipal services (BBMP, BESCOM, BWSSB) and intercepts out-of-domain prompts (software development, entertainment, medical, crypto, general world knowledge) before expensive LLM inference occurs.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CivicGuardrailService`](./CivicGuardrailService.md) | `@Service` Guardrail | Implements deterministic regex classifiers, municipal domain relevance validation, and context-aware guardrail evaluation based on active sub-agent states. |

---

## Guardrail Evaluation Flow
```mermaid
flowchart TD
    UserQuery[User Prompt] --> Guardrail[CivicGuardrailService.isOutOfDomain]
    
    Guardrail -->|1. Explicit Out-of-Domain Match?| Blocked[Trigger Guardrail & Return Civic Notice]
    Guardrail -->|2. Active Specialist Draft In Progress?| Allowed[Pass to Active Specialist Node]
    Guardrail -->|3. Civic Relevance Match?| Allowed
    Guardrail -->|4. Zero Civic Terms & Multi-word?| Blocked
```
