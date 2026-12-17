# Class: `GeocodingService`

- **Package**: `com.cityreporter.ai.service`
- **Source File**: [`GeocodingService.java`](file:///c:/Users/jayantv/OneDrive%20-%20Capgemini/Desktop/GEN%20AI%20Casestudy/cityreporter-ai-service/src/main/java/com/cityreporter/ai/service/GeocodingService.java)

---

## 1. Class Overview & Purpose
`GeocodingService` is responsible for translating geographic decimal coordinates (`latitude, longitude`) into verified human-readable Bengaluru address strings.

It implements a two-tier hybrid geocoding architecture:
1. **Tier 1 (Live OpenStreetMap Nominatim)**: Queries the public OSM Nominatim reverse geocoding API with a customized HTTP `User-Agent` header and parses address components (`display_name`, `suburb`, `neighbourhood`, `postcode`).
2. **Tier 2 (Geodesic Proximity Fallback)**: If Nominatim is offline, rate-limited, or times out, the service calculates the Haversine distance from the coordinates to all 22 pre-configured Bengaluru landmarks in `BengaluruGeography.LANDMARKS`, identifying the nearest landmark and formatting a descriptive location string (e.g., `"Near Indiranagar, Bengaluru (12.9715, 77.6441)"`).

---

## 2. Record: `GeocodeResult`

```java
27:     public record GeocodeResult(
28:             boolean success,
29:             String addressText,
30:             String suburb,
31:             String postcode,
32:             boolean isWithinBengaluru,
33:             String waterBody,
34:             String source
35:     ) {}
```
An immutable record capturing the geocoded payload:
- `success`: Whether a valid location was resolved.
- `addressText`: Full human-readable location address.
- `suburb`: Specific municipal ward/suburb name (e.g. `"Koramangala"`, `"HSR Layout"`).
- `postcode`: Postal PIN code (e.g. `"560034"`).
- `isWithinBengaluru`: Flag indicating whether coordinates fall within BBMP administrative bounds.
- `waterBody`: Name of any protected lake within range, or `null`.
- `source`: Attribution tag (`"OpenStreetMap"`, `"Proximity Geodesic Fallback"`, or `"Coordinate String"`).

---

## 3. Method Walkthrough: `reverseGeocode(Double lat, Double lon)`

```java
37:     public GeocodeResult reverseGeocode(Double lat, Double lon) {
38:         if (lat == null || lon == null) {
39:             return new GeocodeResult(false, "Unknown Location", "", "", false, null, "None");
40:         }
```
- **Lines 38-40**: Defensive null check. Returns an empty `GeocodeResult` if coordinates are absent.

```java
42:         boolean withinBbmp = BengaluruGeography.isWithinBengaluru(lat, lon);
43:         Optional<BengaluruGeography.WaterBody> wb = BengaluruGeography.findWaterBodyAt(lat, lon);
44:         String wbName = wb.map(BengaluruGeography.WaterBody::name).orElse(null);
```
- **Lines 42-44**: Evaluates whether the coordinates fall inside BBMP bounds and checks for any overlapping protected water bodies.

### 3.1 Tier 1: OpenStreetMap Nominatim Reverse Geocoding
```java
46:         // 1. Live OpenStreetMap Reverse Geocoding
47:         try {
48:             String url = String.format("https://nominatim.openstreetmap.org/reverse?lat=%.6f&lon=%.6f&format=json&addressdetails=1", lat, lon);
49:             String json = restClient.get()
50:                     .uri(url)
51:                     .header("User-Agent", "BengaluruCivicResolutionPlatform/1.0")
52:                     .retrieve()
53:                     .body(String.class);
54: 
55:             if (json != null) {
56:                 JsonNode root = objectMapper.readTree(json);
57:                 String displayName = root.path("display_name").asText("");
58:                 JsonNode addr = root.path("address");
59:                 String suburb = addr.path("suburb").asText(addr.path("neighbourhood").asText("Bengaluru"));
60:                 String postcode = addr.path("postcode").asText("");
61: 
62:                 if (!displayName.isBlank()) {
63:                     return new GeocodeResult(true, displayName, suburb, postcode, withinBbmp, wbName, "OpenStreetMap");
64:                 }
65:             }
66:         } catch (Exception e) {
67:             log.info("Nominatim geocoding offline/rate-limited ({}); using nearest landmark geodesic node.", e.getMessage());
68:         }
```
- **Line 51**: Sets required `User-Agent: BengaluruCivicResolutionPlatform/1.0` header to comply with OpenStreetMap Nominatim usage policy.
- **Lines 56-65**: Reads JSON response, extracts `display_name`, `suburb`, and `postcode`, and returns a successful `GeocodeResult`.
- **Lines 66-68**: If Nominatim returns HTTP 429, 503, or times out, catches the exception and logs an info message before falling back.

### 3.2 Tier 2: Nearest Landmark Geodesic Fallback
```java
70:         // 2. Geodesic Proximity Fallback to nearest Bengaluru Landmark
71:         BengaluruGeography.Landmark nearest = null;
72:         double minDistance = Double.MAX_VALUE;
73:         for (BengaluruGeography.Landmark lm : BengaluruGeography.LANDMARKS.values()) {
74:             double d = BengaluruGeography.calculateHaversineDistance(lat, lon, lm.latitude(), lm.longitude());
75:             if (d < minDistance) {
76:                 minDistance = d;
77:                 nearest = lm;
78:             }
79:         }
80: 
81:         if (nearest != null) {
82:             String addr = String.format("Near %s, Bengaluru (%.4f, %.4f)", nearest.name(), lat, lon);
83:             return new GeocodeResult(true, addr, nearest.name(), "", withinBbmp, wbName, "Proximity Geodesic Fallback");
84:         }
85: 
86:         return new GeocodeResult(true, String.format("Bengaluru (%.4f, %.4f)", lat, lon), "Bengaluru", "", withinBbmp, wbName, "Coordinate String");
87:     }
```
- **Lines 73-79**: Iterates over all 22 registered Bengaluru landmarks (Indiranagar, Koramangala, Whitefield, Hebbal, etc.) and calculates the Haversine distance.
- **Lines 81-84**: Identifies the nearest landmark and formats a readable descriptive string:
  `Near <landmark>, Bengaluru (lat, lon)`.
- **Line 86**: Final fallback if no landmark matched.
