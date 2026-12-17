# Class: `BengaluruGeography`

- **Package**: `com.cityreporter.ai.config`
- **Source File**: [`BengaluruGeography.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/config/BengaluruGeography.java)

---

## 1. Class Overview & Purpose
`BengaluruGeography` is a core domain utility class that encapsulates the geographic boundaries, spatial data structures, and geofencing rules for Bengaluru municipal administration (Bruhat Bengaluru Mahanagara Palike - BBMP).

It enforces:
1. **BBMP Municipal Boundary Check**: Validates whether coordinates fall inside Bengaluru's administrative rectangle (Lat 12.75 to 13.20, Lon 77.40 to 77.85).
2. **National Green Tribunal (NGT) Lake Protection**: Detects whether coordinates fall within protected water bodies or their mandatory 30-meter non-construction buffer zones.
3. **Domain Compatibility Guardrails**: Blocks non-sensical physical complaints (e.g. reporting a road pothole or streetlight in the middle of Bellandur Lake).
4. **Haversine Distance Algorithm**: Calculates spherical great-circle distances in meters between two GPS coordinates.
5. **Landmark Geodesic Directory**: Provides fallback GPS mapping for common Bengaluru localities (Koramangala, Indiranagar, Whitefield, HSR, etc.).

---

## 2. Records and Constants

```java
5: public class BengaluruGeography {
6: 
7:     public static final double MIN_LAT = 12.75;
8:     public static final double MAX_LAT = 13.20;
9:     public static final double MIN_LON = 77.40;
10:     public static final double MAX_LON = 77.85;
```
- **Lines 7-10**: Defines the bounding box of Bengaluru metropolitan jurisdiction:
  - Southernmost bound: `12.75° N` (near Electronic City / Bannerghatta border).
  - Northernmost bound: `13.20° N` (near Devanahalli / Yelahanka border).
  - Westernmost bound: `77.40° E` (near Kengeri / Magadi road border).
  - Easternmost bound: `77.85° E` (near Hoskote / Whitefield border).

```java
12:     public record WaterBody(String name, double latitude, double longitude, double radiusMeters) {}
```
- **Line 12**: Java 17+ record `WaterBody` with fields:
  - `name`: Official lake name (e.g., `"Bellandur Lake"`).
  - `latitude`: Centroid latitude.
  - `longitude`: Centroid longitude.
  - `radiusMeters`: Approximate radial surface footprint including the NGT 30m buffer zone.

```java
14:     public static final List<WaterBody> WATER_BODIES = List.of(
15:             new WaterBody("Bellandur Lake", 12.9372, 77.6744, 1100.0),
16:             new WaterBody("Varthur Lake", 12.9560, 77.7280, 1000.0),
17:             new WaterBody("Ulsoor Lake (Halasuru)", 12.9830, 77.6200, 500.0),
18:             new WaterBody("Sankey Tank", 13.0070, 77.5740, 350.0),
19:             new WaterBody("Agara Lake", 12.9240, 77.6350, 450.0),
20:             new WaterBody("Madiwala Lake", 12.9150, 77.6180, 700.0),
21:             new WaterBody("Hebbal Lake", 13.0450, 77.5900, 800.0),
22:             new WaterBody("Nagavara Lake", 13.0480, 77.6180, 600.0),
23:             new WaterBody("Lalbagh Lake", 12.9480, 77.5870, 320.0),
24:             new WaterBody("Yediyur Lake", 12.9290, 77.5760, 250.0),
25:             new WaterBody("Yelahanka Lake", 13.1000, 77.5950, 650.0),
26:             new WaterBody("Jakkur Lake", 13.0780, 77.6080, 750.0),
27:             new WaterBody("Kengeri Lake", 12.9130, 77.4820, 450.0),
28:             new WaterBody("Rachenahalli Lake", 13.0520, 77.6320, 500.0),
29:             new WaterBody("Kaikondrahalli Lake", 12.9120, 77.6780, 450.0),
30:             new WaterBody("Kasavanahalli Lake", 12.9030, 77.6830, 400.0)
31:     );
```
- **Lines 14-31**: An immutable catalog of 16 key water bodies monitored under the Karnataka Tank Conservation and Development Authority (KTCDA) and BBMP Lakes Department.

```java
33:     public record Landmark(String name, double latitude, double longitude, String addressText) {}
35:     public static final Map<String, Landmark> LANDMARKS = new LinkedHashMap<>();
37:     static {
38:         registerLandmark("koramangala", 12.9352, 77.6245, "Koramangala, Bengaluru, Karnataka 560034");
39:         registerLandmark("indiranagar", 12.9719, 77.6412, "Indiranagar, Bengaluru, Karnataka 560038");
            ...
60:     }
```
- **Lines 33-60**: Pre-populates 22 major Bengaluru commercial and residential hubs (Indiranagar, Whitefield, HSR Layout, Malleshwaram, Cubbon Park, etc.) used for fast offline reverse geocoding and landmark matching.

---

## 3. Method-by-Method Code Walkthrough

### 3.1 `isWithinBengaluru(Double lat, Double lon)`
```java
66:     public static boolean isWithinBengaluru(Double lat, Double lon) {
67:         if (lat == null || lon == null) return false;
68:         return lat >= MIN_LAT && lat <= MAX_LAT && lon >= MIN_LON && lon <= MAX_LON;
69:     }
```
- Validates coordinate bounds. Returns `false` if coordinates are outside Bengaluru, allowing the agent to inform citizens that city crews cannot be dispatched outside BBMP jurisdiction.

---

### 3.2 `calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2)`
```java
71:     public static double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2) {
72:         double R = 6371000.0;
73:         double phi1 = Math.toRadians(lat1);
74:         double phi2 = Math.toRadians(lat2);
75:         double deltaPhi = Math.toRadians(lat2 - lat1);
76:         double deltaLambda = Math.toRadians(lon2 - lon1);
77: 
78:         double a = Math.sin(deltaPhi / 2.0) * Math.sin(deltaPhi / 2.0)
79:                 + Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2.0) * Math.sin(deltaLambda / 2.0);
80:         double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
81:         return R * c;
82:     }
```
**Mathematical Derivation**:
Calculates the great-circle distance between two points on a sphere of radius $R = 6,371,000 \text{ meters}$ (mean radius of the Earth).
- $\Delta\phi = \text{radians}(lat_2 - lat_1)$
- $\Delta\lambda = \text{radians}(lon_2 - lon_1)$
- $a = \sin^2\left(\frac{\Delta\phi}{2}\right) + \cos(\phi_1) \cdot \cos(\phi_2) \cdot \sin^2\left(\frac{\Delta\lambda}{2}\right)$
- $c = 2 \cdot \text{atan2}\left(\sqrt{a}, \sqrt{1 - a}\right)$
- $\text{Distance} = R \cdot c$
Returns exact geodesic distance in meters.

---

### 3.3 `findWaterBodyAt(Double lat, Double lon)`
```java
84:     public static Optional<WaterBody> findWaterBodyAt(Double lat, Double lon) {
85:         if (lat == null || lon == null) return Optional.empty();
86:         for (WaterBody wb : WATER_BODIES) {
87:             double dist = calculateHaversineDistance(lat, lon, wb.latitude(), wb.longitude());
88:             if (dist <= wb.radiusMeters()) {
89:                 return Optional.of(wb);
90:             }
91:         }
92:         return Optional.empty();
93:     }
```
- Iterates through the registered lakes and calculates the distance to the point.
- If $dist \le wb.radiusMeters()$, returns an `Optional.of(wb)` signifying that the report coordinates fall inside the lake boundary.

---

### 3.4 `isCategoryIncompatibleWithWater(String categoryCode, String categoryName, String departmentCode)`
```java
95:     public static boolean isCategoryIncompatibleWithWater(String categoryCode, String categoryName, String departmentCode) {
```
- Checks whether a category is physically incompatible with a lake:
  - Roads & Footpaths (`dept.contains("ROAD")`, `name.contains("POTHOLE")`, etc.) $\rightarrow$ `true` (incompatible).
  - Streetlights & Electrical (`dept.contains("ELEC")`, `name.contains("LIGHT")`, etc.) $\rightarrow$ `true` (incompatible).
- Enables the agent to reject physical infrastructure complaints inside water bodies while still allowing water pollution, sewage inflow, or illegal debris dumping complaints.
