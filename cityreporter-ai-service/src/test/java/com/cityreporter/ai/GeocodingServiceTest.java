package com.cityreporter.ai;

import com.cityreporter.ai.config.BengaluruGeography;
import com.cityreporter.ai.service.GeocodingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class GeocodingServiceTest {

    private GeocodingService geocodingService;

    @BeforeEach
    void setUp() {
        geocodingService = new GeocodingService(RestClient.builder().build(), new ObjectMapper());
    }

    @Test
    void testBengaluruBoundsValidation() {
        // Inside Bengaluru (Koramangala, Indiranagar, Whitefield)
        assertTrue(BengaluruGeography.isWithinBengaluru(12.9352, 77.6245));
        assertTrue(BengaluruGeography.isWithinBengaluru(12.9719, 77.6412));
        assertTrue(BengaluruGeography.isWithinBengaluru(12.9698, 77.7499));

        // Outside Bengaluru (Mysuru, Tumakuru, Delhi)
        assertFalse(BengaluruGeography.isWithinBengaluru(12.2958, 76.6394)); // Mysuru
        assertFalse(BengaluruGeography.isWithinBengaluru(28.6139, 77.2090)); // Delhi
        assertFalse(BengaluruGeography.isWithinBengaluru(null, 77.6245));
    }

    @Test
    void testWaterBodyGeofenceDetection() {
        // Center of Bellandur Lake
        Optional<BengaluruGeography.WaterBody> wb = BengaluruGeography.findWaterBodyAt(12.9372, 77.6744);
        assertTrue(wb.isPresent());
        assertEquals("Bellandur Lake", wb.get().name());

        // Center of Sankey Tank
        Optional<BengaluruGeography.WaterBody> sankey = BengaluruGeography.findWaterBodyAt(13.0070, 77.5740);
        assertTrue(sankey.isPresent());
        assertEquals("Sankey Tank", sankey.get().name());

        // Dry land outside lakes (MG Road)
        Optional<BengaluruGeography.WaterBody> dryLand = BengaluruGeography.findWaterBodyAt(12.9756, 77.6066);
        assertFalse(dryLand.isPresent());
    }

    @Test
    void testCategoryWaterIncompatibility() {
        // Pothole on lake -> incompatible
        assertTrue(BengaluruGeography.isCategoryIncompatibleWithWater("ROADS_POTHOLE", "Potholes & Road Damage", "ROADS"));
        assertTrue(BengaluruGeography.isCategoryIncompatibleWithWater("ELECTRICAL_STREETLIGHT", "Broken Streetlight", "ELECTRICAL"));

        // Sewage or water leak -> compatible
        assertFalse(BengaluruGeography.isCategoryIncompatibleWithWater("WATER_LEAKAGE", "Water Leakage & Drainage Blockage", "WATER"));
        assertFalse(BengaluruGeography.isCategoryIncompatibleWithWater("SOLID_WASTE_DUMP", "Garbage Dumps", "SANITATION"));
    }
}
