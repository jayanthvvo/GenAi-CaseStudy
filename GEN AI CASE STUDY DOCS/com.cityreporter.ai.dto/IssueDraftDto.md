# Class: `IssueDraftDto`

- **Package**: `com.cityreporter.ai.dto`
- **Source File**: [`IssueDraftDto.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/dto/IssueDraftDto.java)

---

## 1. Class Overview & Purpose
`IssueDraftDto` represents an in-progress municipal complaint draft being collaboratively refined across LangGraph nodes. Because issue filing in the real world is an iterative multi-turn process (identifying category $\rightarrow$ extracting diagnostic specifics $\rightarrow$ resolving coordinates $\rightarrow$ checking duplicates $\rightarrow$ reviewing summary), `IssueDraftDto` accumulates state across user messages until dispatch.

Implements `java.io.Serializable` to support session checkpointing and caching.

---

## 2. Line-by-Line Code Breakdown

```java
1: package com.cityreporter.ai.dto;
2: 
3: import com.fasterxml.jackson.annotation.JsonAlias;
4: import com.fasterxml.jackson.annotation.JsonProperty;
5: 
6: import java.io.Serializable;
7: import java.util.*;
8: 
9: public class IssueDraftDto implements Serializable {
10: 
11:     private static final long serialVersionUID = 1L;
```
- **Lines 1-11**: Declares class implementing `Serializable` with explicit `serialVersionUID = 1L` for binary compatibility across session updates.

```java
13:     @JsonProperty("category_id")
14:     @JsonAlias("categoryId")
15:     private Integer categoryId;
16: 
17:     @JsonProperty("category_code")
18:     @JsonAlias("categoryCode")
19:     private String categoryCode;
20: 
21:     @JsonProperty("category_name")
22:     @JsonAlias("categoryName")
23:     private String categoryName;
24: 
25:     @JsonProperty("department_code")
26:     @JsonAlias("departmentCode")
27:     private String departmentCode;
```
- **Lines 13-27**: Departmental taxonomy mapping:
  - `categoryId`: Foreign key ID (1 = Roads, 2 = Electrical, 3 = Sanitation, 4 = Water).
  - `categoryCode`: Standard system code (e.g., `ROADS_POTHOLE`, `ELECTRICAL_STREETLIGHT`).
  - `categoryName`: Display label (e.g., `Potholes & Road Damage`).
  - `departmentCode`: Municipal agency (`ROADS`, `ELECTRICAL`, `SANITATION`, `WATER`).

```java
29:     private String title;
30:     private String description;
31: 
32:     @JsonProperty("address_text")
33:     @JsonAlias("addressText")
34:     private String addressText;
35: 
36:     private Double latitude;
37:     private Double longitude;
38:     private String priority = "MEDIUM";
```
- **Lines 29-38**:
  - `title`: Short title (e.g. "Potholes & Road Damage near Indiranagar, Bengaluru").
  - `description`: Detailed user narrative.
  - `addressText`: Geocoded human-readable location address.
  - `latitude` / `longitude`: Exact GPS decimal coordinates.
  - `priority`: Urgency level (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`), initialized to `"MEDIUM"`.

```java
40:     @JsonProperty("attachment_keys")
41:     @JsonAlias("attachmentKeys")
42:     private List<String> attachmentKeys = new ArrayList<>();
```
- **Lines 40-42**: `attachmentKeys`: List of photo storage references.

```java
44:     @JsonProperty("domain_diagnostics")
45:     @JsonAlias("domainDiagnostics")
46:     private Map<String, Object> domainDiagnostics = new LinkedHashMap<>();
```
- **Lines 44-46**: `domainDiagnostics`: Dynamic map capturing specialized technical diagnostics gathered by specialist nodes:
  - For Roads: `depth` (e.g. "Deep Crater (>4 inches)"), `position`, `traffic_hazard`.
  - For Electrical: `hazard_level` (e.g. "CRITICAL - Active Sparking / Hanging Wires"), `pole_tag`.
  - For Sanitation: `waste_type` (e.g. "Chronic Garbage Blackspot", "C&D Debris").
  - For Water: `issue_type` (e.g. "Open / Broken Manhole Cover", "Major Potable Water Pipeline Burst").

```java
48:     public IssueDraftDto() {}
49:     // Getters and Setters (Lines 50 to 86)
```
- **Lines 48-86**: Default constructor and standard getter/setter methods.
