package com.cityreporter.ai.service;

import com.cityreporter.ai.config.BengaluruGeography;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public GeocodingService(@Qualifier("generalRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public record GeocodeResult(
            boolean success,
            String addressText,
            String suburb,
            String postcode,
            boolean isWithinBengaluru,
            String waterBody,
            String source,
            Double latitude,
            Double longitude
    ) {
        public GeocodeResult(
                boolean success,
                String addressText,
                String suburb,
                String postcode,
                boolean isWithinBengaluru,
                String waterBody,
                String source
        ) {
            this(success, addressText, suburb, postcode, isWithinBengaluru, waterBody, source, null, null);
        }
    }

    public GeocodeResult forwardGeocode(String locationQuery) {
        if (locationQuery == null || locationQuery.isBlank()) {
            return new GeocodeResult(false, "Empty location query", "", "", false, null, "None", null, null);
        }

        String trimmed = locationQuery.trim();
        String lower = trimmed.toLowerCase();

        // 1. Live OpenStreetMap Nominatim forward search scoped to Bengaluru
        try {
            String q = lower.contains("bengaluru") || lower.contains("bangalore")
                    ? trimmed
                    : trimmed + ", Bengaluru, Karnataka, India";
            String encoded = URLEncoder.encode(q, StandardCharsets.UTF_8);
            String url = "https://nominatim.openstreetmap.org/search?q=" + encoded + "&format=json&limit=1&addressdetails=1";
            String json = restClient.get()
                    .uri(url)
                    .header("User-Agent", "BengaluruCivicResolutionPlatform/1.0")
                    .retrieve()
                    .body(String.class);

            if (json != null && !json.isBlank()) {
                JsonNode root = objectMapper.readTree(json);
                if (root.isArray() && !root.isEmpty()) {
                    JsonNode first = root.get(0);
                    double lat = Double.parseDouble(first.path("lat").asText());
                    double lon = Double.parseDouble(first.path("lon").asText());
                    String displayName = first.path("display_name").asText(trimmed);
                    JsonNode addr = first.path("address");
                    String suburb = addr.path("suburb").asText(addr.path("neighbourhood").asText("Bengaluru"));
                    String postcode = addr.path("postcode").asText("");
                    boolean withinBbmp = BengaluruGeography.isWithinBengaluru(lat, lon);
                    String wbName = BengaluruGeography.findWaterBodyAt(lat, lon)
                            .map(BengaluruGeography.WaterBody::name).orElse(null);
                    return new GeocodeResult(true, displayName, suburb, postcode, withinBbmp, wbName, "OpenStreetMap", lat, lon);
                }
            }
        } catch (Exception e) {
            log.info("Nominatim forward geocoding unavailable ({}); checking Bengaluru landmark registry.", e.getMessage());
        }

        // 2. Fallback to Bengaluru Geography Landmark coordinates
        for (var entry : BengaluruGeography.LANDMARKS.entrySet()) {
            if (lower.contains(entry.getKey())) {
                BengaluruGeography.Landmark lm = entry.getValue();
                String wbName = BengaluruGeography.findWaterBodyAt(lm.latitude(), lm.longitude())
                        .map(BengaluruGeography.WaterBody::name).orElse(null);
                return new GeocodeResult(
                        true,
                        lm.addressText(),
                        lm.name(),
                        "",
                        BengaluruGeography.isWithinBengaluru(lm.latitude(), lm.longitude()),
                        wbName,
                        "BengaluruLandmarkRegistry",
                        lm.latitude(),
                        lm.longitude()
                );
            }
        }

        return new GeocodeResult(false, "Could not resolve location: " + trimmed, "", "", false, null, "Unresolved", null, null);
    }

    public GeocodeResult reverseGeocode(Double lat, Double lon) {
        if (lat == null || lon == null) {
            return new GeocodeResult(false, "Unknown Location", "", "", false, null, "None", null, null);
        }

        boolean withinBbmp = BengaluruGeography.isWithinBengaluru(lat, lon);
        Optional<BengaluruGeography.WaterBody> wb = BengaluruGeography.findWaterBodyAt(lat, lon);
        String wbName = wb.map(BengaluruGeography.WaterBody::name).orElse(null);

        // 1. Live OpenStreetMap Reverse Geocoding
        try {
            String url = String.format(Locale.US, "https://nominatim.openstreetmap.org/reverse?lat=%.6f&lon=%.6f&format=json&addressdetails=1", lat, lon);
            String json = restClient.get()
                    .uri(url)
                    .header("User-Agent", "BengaluruCivicResolutionPlatform/1.0")
                    .retrieve()
                    .body(String.class);

            if (json != null) {
                JsonNode root = objectMapper.readTree(json);
                String displayName = root.path("display_name").asText("");
                JsonNode addr = root.path("address");
                String suburb = addr.path("suburb").asText(addr.path("neighbourhood").asText("Bengaluru"));
                String postcode = addr.path("postcode").asText("");

                if (!displayName.isBlank()) {
                    return new GeocodeResult(true, displayName, suburb, postcode, withinBbmp, wbName, "OpenStreetMap", lat, lon);
                }
            }
        } catch (Exception e) {
            log.info("Nominatim geocoding offline/rate-limited ({}); using nearest landmark geodesic node.", e.getMessage());
        }

        // 2. Geodesic Proximity Fallback to nearest Bengaluru Landmark
        BengaluruGeography.Landmark nearest = null;
        double minDistance = Double.MAX_VALUE;
        for (BengaluruGeography.Landmark lm : BengaluruGeography.LANDMARKS.values()) {
            double d = BengaluruGeography.calculateHaversineDistance(lat, lon, lm.latitude(), lm.longitude());
            if (d < minDistance) {
                minDistance = d;
                nearest = lm;
            }
        }

        if (nearest != null) {
            String addr = String.format("Near %s, Bengaluru (%.4f, %.4f)", nearest.name(), lat, lon);
            return new GeocodeResult(true, addr, nearest.name(), "", withinBbmp, wbName, "Proximity Geodesic Fallback", lat, lon);
        }

        return new GeocodeResult(true, String.format("Bengaluru (%.4f, %.4f)", lat, lon), "Bengaluru", "", withinBbmp, wbName, "Coordinate String", lat, lon);
    }
}
