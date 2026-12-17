package com.example.demo.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SpatialServiceTest {

    @Test
    void testHaversineDistanceCalculation() {
        // Bengaluru Vidhana Soudha to MG Road Metro (~1.8 km)
        double lat1 = 12.9797;
        double lon1 = 77.5907;
        double lat2 = 12.9756;
        double lon2 = 77.6066;

        double distance = SpatialService.calculateHaversineDistance(lat1, lon1, lat2, lon2);

        // Distance should be approximately 1780 meters
        assertTrue(distance > 1500 && distance < 2100, "Distance should be around 1.8 km, but was: " + distance);
    }

    @Test
    void testZeroDistanceForSameCoordinates() {
        double lat = 12.9716;
        double lon = 77.5946;

        double distance = SpatialService.calculateHaversineDistance(lat, lon, lat, lon);

        assertEquals(0.0, distance, 0.001, "Distance between identical points must be 0");
    }

    @Test
    void testWaterBodyDetectionInsideLakes() {
        // Center of Bellandur Lake (12.9372, 77.6744)
        SpatialService.WaterBody bellandur = SpatialService.findWaterBodyAt(12.9372, 77.6744);
        assertNotNull(bellandur, "Coordinates should be identified as inside Bellandur Lake");
        assertEquals("Bellandur Lake", bellandur.name());

        // Center of Sankey Tank (13.0070, 77.5740)
        SpatialService.WaterBody sankey = SpatialService.findWaterBodyAt(13.0070, 77.5740);
        assertNotNull(sankey, "Coordinates should be identified as inside Sankey Tank");
        assertEquals("Sankey Tank", sankey.name());

        // MG Road central business junction (land coordinate - no lake)
        SpatialService.WaterBody land = SpatialService.findWaterBodyAt(12.9756, 77.6066);
        assertNull(land, "Land coordinate should not match any water body");
    }

    @Test
    void testCategoryIncompatibilityWithWater() {
        // Land-only categories should be incompatible
        assertTrue(SpatialService.isCategoryIncompatibleWithWater("ROADS_POTHOLE", "Potholes & Road Damage", "ROADS"));
        assertTrue(SpatialService.isCategoryIncompatibleWithWater("ROADS_SIDEWALK", "Damaged Footpaths & Sidewalks", "ROADS"));
        assertTrue(SpatialService.isCategoryIncompatibleWithWater("ELEC_LIGHT", "Broken Streetlights", "ELEC"));

        // Water and sanitation categories should be compatible with water bodies
        assertFalse(SpatialService.isCategoryIncompatibleWithWater("WATER_DRAIN", "Water Leakage & Drainage Blockage", "WATER"));
        assertFalse(SpatialService.isCategoryIncompatibleWithWater("SANI_GARBAGE", "Garbage & Illegal Dumping", "SANI"));
    }
}
