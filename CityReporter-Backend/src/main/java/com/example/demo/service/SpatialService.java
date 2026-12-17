package com.example.demo.service;

import com.example.demo.dto.response.NearbyIssueDto;
import com.example.demo.model.AttachmentType;
import com.example.demo.model.Issue;
import com.example.demo.model.IssueAttachment;
import com.example.demo.model.IssueStatus;
import com.example.demo.repository.IssueAttachmentRepository;
import com.example.demo.repository.IssueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class SpatialService {

    private static final double EARTH_RADIUS_METERS = 6371000.0;
    private static final double METERS_PER_DEGREE_LAT = 111320.0;

    public record WaterBody(String name, double latitude, double longitude, double radiusMeters) {}

    public static final List<WaterBody> BENGALURU_WATER_BODIES = List.of(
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

    public static WaterBody findWaterBodyAt(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            return null;
        }
        for (WaterBody wb : BENGALURU_WATER_BODIES) {
            double dist = calculateHaversineDistance(latitude, longitude, wb.latitude(), wb.longitude());
            if (dist <= wb.radiusMeters()) {
                return wb;
            }
        }
        return null;
    }

    public static boolean isCategoryIncompatibleWithWater(String categoryCode, String categoryName, String departmentCode) {
        String code = categoryCode != null ? categoryCode.toUpperCase() : "";
        String name = categoryName != null ? categoryName.toUpperCase() : "";
        String dept = departmentCode != null ? departmentCode.toUpperCase() : "";

        // Road / Public works
        if (dept.contains("ROAD") || code.contains("ROAD") || code.contains("POTHOLE") || code.contains("SIDEWALK")) {
            return true;
        }
        if (name.contains("POTHOLE") || name.contains("ROAD") || name.contains("FOOTPATH") || name.contains("SIDEWALK") || name.contains("ASPHALT")) {
            return true;
        }

        // Electrical / Lighting
        if (dept.contains("ELEC") || code.contains("LIGHT") || code.contains("POLE") || code.contains("ELEC")) {
            return true;
        }
        if (name.contains("STREETLIGHT") || name.contains("LIGHT") || name.contains("POLE") || name.contains("ELECTRIC")) {
            return true;
        }

        return false;
    }

    private final IssueRepository issueRepository;
    private final IssueAttachmentRepository attachmentRepository;

    public SpatialService(IssueRepository issueRepository, IssueAttachmentRepository attachmentRepository) {
        this.issueRepository = issueRepository;
        this.attachmentRepository = attachmentRepository;
    }

    public static double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(rLat1) * Math.cos(rLat2) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_METERS * c;
    }

    @Transactional(readOnly = true)
    public List<NearbyIssueDto> findNearbyIssues(Double latitude, Double longitude, Long categoryId, Double radiusMeters) {
        if (latitude == null || longitude == null || categoryId == null) {
            return Collections.emptyList();
        }

        double radius = radiusMeters != null ? radiusMeters : 100.0;

        // Compute Bounding Box
        double deltaLat = radius / METERS_PER_DEGREE_LAT;
        double cosLat = Math.cos(Math.toRadians(latitude));
        double deltaLon = radius / (METERS_PER_DEGREE_LAT * Math.max(cosLat, 0.0001));

        double minLat = latitude - deltaLat;
        double maxLat = latitude + deltaLat;
        double minLon = longitude - deltaLon;
        double maxLon = longitude + deltaLon;

        // Exclude resolved, closed, and rejected issues so citizens can file new complaints at fixed locations
        List<IssueStatus> excludedStatuses = Arrays.asList(IssueStatus.RESOLVED, IssueStatus.CLOSED, IssueStatus.REJECTED);
        List<Issue> candidates = issueRepository.findCandidatesInBoundingBox(categoryId, excludedStatuses, minLat, maxLat, minLon, maxLon);

        List<NearbyCandidate> matches = new ArrayList<>();
        for (Issue issue : candidates) {
            double distance = calculateHaversineDistance(latitude, longitude, issue.getLatitude(), issue.getLongitude());
            if (distance <= radius) {
                matches.add(new NearbyCandidate(issue, distance));
            }
        }

        matches.sort(Comparator.comparingDouble(NearbyCandidate::getDistance));

        List<NearbyIssueDto> result = new ArrayList<>();
        for (NearbyCandidate candidate : matches) {
            Issue issue = candidate.getIssue();
            List<IssueAttachment> attachments = attachmentRepository.findByIssueIdAndAttachmentType(issue.getId(), AttachmentType.INITIAL_EVIDENCE);
            String thumbnailUrl = attachments.isEmpty() ? null : attachments.get(0).getFileUrl();
            result.add(NearbyIssueDto.from(issue, candidate.getDistance(), thumbnailUrl));
        }

        return result;
    }

    private static class NearbyCandidate {
        private final Issue issue;
        private final double distance;

        public NearbyCandidate(Issue issue, double distance) {
            this.issue = issue;
            this.distance = distance;
        }

        public Issue getIssue() { return issue; }
        public double getDistance() { return distance; }
    }
}
