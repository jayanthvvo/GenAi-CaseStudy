package com.cityreporter.ai.config;

import java.util.*;

public class BengaluruGeography {

    public static final double MIN_LAT = 12.75;
    public static final double MAX_LAT = 13.20;
    public static final double MIN_LON = 77.40;
    public static final double MAX_LON = 77.85;

    public record WaterBody(String name, double latitude, double longitude, double radiusMeters) {}

    public static final List<WaterBody> WATER_BODIES = List.of(
            new WaterBody("Bellandur Lake", 12.9372, 77.6744, 1100.0),
            new WaterBody("Varthur Lake", 12.9560, 77.7280, 1000.0),
            new WaterBody("Ulsoor Lake (Halasuru)", 12.9830, 77.6200, 500.0),
            new WaterBody("Sankey Tank", 13.0070, 77.5740, 350.0),
            new WaterBody("Agara Lake", 12.9240, 77.6350, 450.0),
            new WaterBody("Madiwala Lake", 12.9150, 77.6180, 700.0),
            new WaterBody("Hebbal Lake", 13.0450, 77.5900, 800.0),
            new WaterBody("Nagavara Lake", 13.0480, 77.6180, 600.0),
            new WaterBody("Lalbagh Lake", 12.9480, 77.5870, 320.0),
            new WaterBody("Yediyur Lake", 12.9290, 77.5760, 250.0),
            new WaterBody("Yelahanka Lake", 13.1000, 77.5950, 650.0),
            new WaterBody("Jakkur Lake", 13.0780, 77.6080, 750.0),
            new WaterBody("Kengeri Lake", 12.9130, 77.4820, 450.0),
            new WaterBody("Rachenahalli Lake", 13.0520, 77.6320, 500.0),
            new WaterBody("Kaikondrahalli Lake", 12.9120, 77.6780, 450.0),
            new WaterBody("Kasavanahalli Lake", 12.9030, 77.6830, 400.0)
    );

    public record Landmark(String name, double latitude, double longitude, String addressText) {}

    public static final Map<String, Landmark> LANDMARKS = new LinkedHashMap<>();

    static {
        registerLandmark("koramangala", 12.9352, 77.6245, "Koramangala, Bengaluru, Karnataka 560034");
        registerLandmark("indiranagar", 12.9719, 77.6412, "Indiranagar, Bengaluru, Karnataka 560038");
        registerLandmark("whitefield", 12.9698, 77.7499, "Whitefield, Bengaluru, Karnataka 560066");
        registerLandmark("hsr layout", 12.9121, 77.6446, "HSR Layout, Bengaluru, Karnataka 560102");
        registerLandmark("hsr", 12.9121, 77.6446, "HSR Layout, Bengaluru, Karnataka 560102");
        registerLandmark("jayanagar", 12.9308, 77.5838, "Jayanagar, Bengaluru, Karnataka 560041");
        registerLandmark("mg road", 12.9756, 77.6066, "MG Road, Bengaluru, Karnataka 560001");
        registerLandmark("malleshwaram", 13.0031, 77.5643, "Malleshwaram, Bengaluru, Karnataka 560003");
        registerLandmark("hebbal", 13.0358, 77.5970, "Hebbal, Bengaluru, Karnataka 560024");
        registerLandmark("electronic city", 12.8399, 77.6770, "Electronic City, Bengaluru, Karnataka 560100");
        registerLandmark("marathahalli", 12.9591, 77.6974, "Marathahalli, Bengaluru, Karnataka 560037");
        registerLandmark("rajajinagar", 12.9982, 77.5530, "Rajajinagar, Bengaluru, Karnataka 560010");
        registerLandmark("btm layout", 12.9166, 77.6101, "BTM Layout, Bengaluru, Karnataka 560068");
        registerLandmark("btm", 12.9166, 77.6101, "BTM Layout, Bengaluru, Karnataka 560068");
        registerLandmark("banashankari", 12.9255, 77.5468, "Banashankari, Bengaluru, Karnataka 560070");
        registerLandmark("bellandur", 12.9304, 77.6784, "Bellandur, Bengaluru, Karnataka 560103");
        registerLandmark("cubbon park", 12.9763, 77.5929, "Cubbon Park, Bengaluru, Karnataka 560001");
        registerLandmark("majestic", 12.9767, 77.5713, "Majestic Kempegowda, Bengaluru, Karnataka 560009");
        registerLandmark("yelahanka", 13.1007, 77.5963, "Yelahanka, Bengaluru, Karnataka 560064");
        registerLandmark("sarjapur", 12.9103, 77.6773, "Sarjapur Road, Bengaluru, Karnataka 560102");
        registerLandmark("jp nagar", 12.9063, 77.5857, "JP Nagar, Bengaluru, Karnataka 560078");
        registerLandmark("kengeri", 12.9081, 77.4851, "Kengeri, Bengaluru, Karnataka 560060");
    }

    private static void registerLandmark(String name, double lat, double lon, String address) {
        LANDMARKS.put(name.toLowerCase(), new Landmark(name, lat, lon, address));
    }

    public static boolean isWithinBengaluru(Double lat, Double lon) {
        if (lat == null || lon == null) return false;
        return lat >= MIN_LAT && lat <= MAX_LAT && lon >= MIN_LON && lon <= MAX_LON;
    }

    public static double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000.0;
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double deltaPhi = Math.toRadians(lat2 - lat1);
        double deltaLambda = Math.toRadians(lon2 - lon1);

        double a = Math.sin(deltaPhi / 2.0) * Math.sin(deltaPhi / 2.0)
                + Math.cos(phi1) * Math.cos(phi2) * Math.sin(deltaLambda / 2.0) * Math.sin(deltaLambda / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return R * c;
    }

    public static Optional<WaterBody> findWaterBodyAt(Double lat, Double lon) {
        if (lat == null || lon == null) return Optional.empty();
        for (WaterBody wb : WATER_BODIES) {
            double dist = calculateHaversineDistance(lat, lon, wb.latitude(), wb.longitude());
            if (dist <= wb.radiusMeters()) {
                return Optional.of(wb);
            }
        }
        return Optional.empty();
    }

    public static boolean isCategoryIncompatibleWithWater(String categoryCode, String categoryName, String departmentCode) {
        String code = categoryCode != null ? categoryCode.toUpperCase() : "";
        String name = categoryName != null ? categoryName.toUpperCase() : "";
        String dept = departmentCode != null ? departmentCode.toUpperCase() : "";

        // Roads & Footpaths
        if (dept.contains("ROAD") || code.contains("ROAD") || code.contains("POTHOLE") || code.contains("SIDEWALK")) return true;
        if (name.contains("POTHOLE") || name.contains("ROAD") || name.contains("FOOTPATH") || name.contains("SIDEWALK") || name.contains("ASPHALT")) return true;

        // Streetlights & Electrical
        if (dept.contains("ELEC") || code.contains("LIGHT") || code.contains("POLE") || code.contains("ELEC")) return true;
        if (name.contains("STREETLIGHT") || name.contains("LIGHT") || name.contains("POLE") || name.contains("ELECTRIC")) return true;

        return false;
    }
}
