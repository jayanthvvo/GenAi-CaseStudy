package com.mcp.service;

import com.mcp.model.McpResource;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ResourceRegistry {

    private final Map<String, McpResource> resources = new ConcurrentHashMap<>();

    public ResourceRegistry() {
        initCivicResources();
    }

    private void initCivicResources() {
        registerResource(new McpResource(
                "civic://sop/bbmp-roads",
                "BBMP Pothole & Road Repair SOP",
                "Standard operating procedure for asphalt pothole patching, compaction, and edge sealing in Bengaluru municipal wards.",
                "text/markdown",
                """
                # BBMP Pothole & Asphalt Patching SOP
                1. **Safety Perimeter**: Place reflective cones 30 meters ahead of work zone.
                2. **Excavation**: Cut deteriorated pothole edges to rectangular vertical faces using a pavement saw.
                3. **Cleaning**: Blow out all loose aggregate, dust, and water using compressed air.
                4. **Tack Coat**: Spray cationic bitumen emulsion (SS-1/RS-1) uniformly at 0.25 kg/m².
                5. **Asphalt Mix**: Apply hot bituminous concrete mix at recommended temperature (140°C - 160°C).
                6. **Compaction**: Compact with minimum 8-10 ton vibratory roller from outside edges towards the center until zero rutting is observed.
                7. **Verification**: Pavement must be flush with surrounding road surface (±3mm tolerance).
                """
        ));

        registerResource(new McpResource(
                "civic://sop/bescom-electrical",
                "BESCOM Electrical Hazard & Snapped Wire SOP",
                "Safety and technical isolation guidelines for fallen high-tension wires, transformer sparking, and street light electrical faults.",
                "text/markdown",
                """
                # BESCOM Electrical Hazard Emergency Protocol
                1. **Life Safety First**: NEVER approach a fallen conductor. Assume ALL lines are energized at 11kV/415V.
                2. **Perimeter**: Cordon off a minimum 10-meter danger zone using yellow caution tape or barricades.
                3. **Emergency Hotline**: Call 1912 BESCOM 24x7 Control Room to trip the feeder breaker immediately.
                4. **Isolation Verification**: Verify zero voltage with a calibrated proximity voltage detector.
                5. **Temporary Earthing**: Apply portable earthing leads on both sides of the repair section before handling conductors.
                6. **Resolution Sign-off**: Conduct insulation resistance test before re-energizing the line.
                """
        ));

        registerResource(new McpResource(
                "civic://sop/bwssb-water",
                "BWSSB Water Main Leakage & Drainage Blockage SOP",
                "Diagnostic and repair protocol for potable water main bursts, sewage overflows, and storm water drain blocks.",
                "text/markdown",
                """
                # BWSSB Water & Drainage Emergency SOP
                1. **Containment**: Isolate the damaged pipeline section using upstream sluice valves to prevent contamination and road caving.
                2. **Dewatering**: Deploy submersible slurry pumps to drain muddy water from excavation trench.
                3. **Pipe Assessment**: Identify if DI, CI, or HDPE pipe requires collar clamp or segment replacement.
                4. **Drainage Jetting**: For manhole blockages, deploy high-pressure super-sucker jetting vehicles. Never enter manholes without gas testing (H2S, CH4, CO).
                5. **Disinfection**: Flush repaired water main with chlorinated water (50 ppm free chlorine) prior to restoring municipal supply.
                """
        ));

        registerResource(new McpResource(
                "civic://sop/bbmp-sanitation",
                "BBMP Solid Waste & Illegal Dumping SOP",
                "Guidelines for clearing chronic waste blackspots, commercial waste violations, and debris clearance.",
                "text/markdown",
                """
                # BBMP Solid Waste Management SOP
                1. **Blackspot Clearing**: Deploy Bobcat loader and tipper truck to clear accumulated mixed waste.
                2. **Disinfection & Lime Spray**: Treat the cleared ground with bleaching powder and lime to eliminate odor and pathogens.
                3. **Beautification & Deterrence**: Install street lights, Rangoli art, or potted plants at chronic spots.
                4. **Enforcement**: Issue spot fines (₹5,000 for commercial, ₹1,000 for domestic) under KMC Act Section 256 for repeated violators.
                """
        ));

        registerResource(new McpResource(
                "civic://zones/bengaluru",
                "Bengaluru BBMP Municipal Zones",
                "The 8 administrative zones governing municipal operations across 243 wards in Bengaluru.",
                "application/json",
                """
                {
                  "zones": [
                    {"id": 1, "name": "East Zone", "wards": "Wards 59-88", "headquarters": "Mayo Hall"},
                    {"id": 2, "name": "West Zone", "wards": "Wards 89-130", "headquarters": "Malleshwaram"},
                    {"id": 3, "name": "South Zone", "wards": "Wards 131-171", "headquarters": "Jayanagar"},
                    {"id": 4, "name": "Bommanahalli Zone", "wards": "Wards 172-192", "headquarters": "Begur Road"},
                    {"id": 5, "name": "Dasarahalli Zone", "wards": "Wards 11-30", "headquarters": "Hesaraghatta Main Road"},
                    {"id": 6, "name": "Mahadevapura Zone", "wards": "Wards 81-86, 149-152", "headquarters": "Whitefield Road"},
                    {"id": 7, "name": "Rajarajeshwarinagar Zone", "wards": "Wards 31-48", "headquarters": "Rajarajeshwarinagar"},
                    {"id": 8, "name": "Yelahanka Zone", "wards": "Wards 1-10", "headquarters": "Byatarayanapura"}
                  ]
                }
                """
        ));
    }

    public void registerResource(McpResource resource) {
        resources.put(resource.getUri(), resource);
    }

    public List<McpResource> listResources() {
        return new ArrayList<>(resources.values());
    }

    public McpResource getResource(String uri) {
        return resources.get(uri);
    }
}
