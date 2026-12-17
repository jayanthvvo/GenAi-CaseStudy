package com.cityreporter.ai.graph;

import com.cityreporter.ai.agent.AgentSessionContext;
import com.cityreporter.ai.agent.AgentSessionRegistry;
import com.cityreporter.ai.agent.AgentTool;
import com.cityreporter.ai.agent.GoalStatus;
import com.cityreporter.ai.agent.LangGraphReactEngine;
import com.cityreporter.ai.client.CityReporterBackendClient;
import com.cityreporter.ai.client.CityReporterMcpClient;
import com.cityreporter.ai.client.OpenAiApiClient;
import com.cityreporter.ai.config.BengaluruGeography;
import com.cityreporter.ai.dto.ChatRequestDto;
import com.cityreporter.ai.dto.ChatResponseDto;
import com.cityreporter.ai.dto.IssueDraftDto;
import com.cityreporter.ai.rag.CivicRagService;
import com.cityreporter.ai.service.GeocodingService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Citizen AI Orchestrator powered by LangGraph ReAct ({@link LangGraphReactEngine}).
 * Zero keyword routing and zero regex guardrails: every intent, clarification,
 * tool call, duplicate check, submission, and goal lock is driven purely by the LLM and tools.
 */
@Service
public class CivicLangGraphOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(CivicLangGraphOrchestrator.class);

    private final LangGraphReactEngine reactEngine;
    private final CivicRagService ragService;
    private final OpenAiApiClient openAiClient;
    private final CityReporterBackendClient backendClient;
    private final GeocodingService geocodingService;
    private final CityReporterMcpClient mcpClient;

    private final AgentSessionRegistry<CitizenSession> sessionStore =
            new AgentSessionRegistry<>(CitizenSession::new);

    @Autowired
    public CivicLangGraphOrchestrator(
            LangGraphReactEngine reactEngine,
            CivicRagService ragService,
            OpenAiApiClient openAiClient,
            CityReporterBackendClient backendClient,
            GeocodingService geocodingService,
            CityReporterMcpClient mcpClient) {
        this.reactEngine = reactEngine;
        this.ragService = ragService;
        this.openAiClient = openAiClient;
        this.backendClient = backendClient;
        this.geocodingService = geocodingService;
        this.mcpClient = mcpClient;
    }

    /**
     * Backwards-compatible constructor used by unit tests without full Spring context.
     */
    public CivicLangGraphOrchestrator(
            CivicRagService ragService,
            OpenAiApiClient openAiClient,
            CityReporterBackendClient backendClient,
            GeocodingService geocodingService) {
        this(new LangGraphReactEngine(openAiClient), ragService, openAiClient, backendClient, geocodingService, null);
    }

    public static class CitizenSession extends AgentSessionContext {
        private IssueDraftDto draft = new IssueDraftDto();
        private boolean duplicateChecked;
        private List<Map<String, Object>> nearbyCandidates = new ArrayList<>();
        private boolean requiresConfirmation;
        private boolean requiresPhoto;
        private boolean complete;
        private String trackingNumber;
        private Integer createdIssueId;

        private String authToken;
        private String userRole;
        private String userName;
        private String userEmail;
        private Double requestLat;
        private Double requestLon;
        private String requestAddressText;

        public void resetDraftOnly() {
            draft = new IssueDraftDto();
            duplicateChecked = false;
            nearbyCandidates = new ArrayList<>();
            requiresConfirmation = false;
            requiresPhoto = false;
        }

        public void resetCompletedWorkflowIfFinished() {
            if (complete || getGoalStatus() == GoalStatus.ACHIEVED) {
                resetDraftOnly();
                complete = false;
                trackingNumber = null;
                createdIssueId = null;
            }
        }

        public boolean hasOpenComplaintDraft() {
            return !complete
                    && getGoalStatus() == GoalStatus.IN_PROGRESS
                    && draft != null
                    && (draft.getCategoryId() != null
                            || (draft.getTitle() != null && !draft.getTitle().isBlank())
                            || (draft.getDescription() != null && !draft.getDescription().isBlank())
                            || (draft.getAddressText() != null && !draft.getAddressText().isBlank())
                            || draft.getLatitude() != null);
        }
    }

    public ChatResponseDto processTurn(ChatRequestDto request) {
        String sessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId().trim()
                : "default-session";

        CitizenSession session = sessionStore.getOrCreate(sessionId);

        synchronized (session) {
            if (session.isCleared()) {
                session = sessionStore.getOrCreate(sessionId);
            }
            if (!session.claimOrVerifyOwner(request.getUserId())) {
                return buildResponse(sessionId, session,
                        "Session ownership mismatch: you do not have access to this conversation session.",
                        "SESSION_FORBIDDEN", List.of(), List.of(), Map.of());
            }
            session.prepareForNewUserTurn();
            session.resetCompletedWorkflowIfFinished();

            session.authToken = request.getAuthToken();
            session.userRole = request.getUserRole();
            session.userName = request.getUserName();
            session.userEmail = request.getUserEmail();
            session.requestLat = request.getLatitude();
            session.requestLon = request.getLongitude();
            session.requestAddressText = (request.getAddressText() != null && !request.getAddressText().isBlank())
                    ? request.getAddressText().trim()
                    : null;

            List<String> incomingKeys = sanitizeKeys(request.getAttachmentKeys());
            if (!incomingKeys.isEmpty()) {
                session.draft.setAttachmentKeys(new ArrayList<>(new LinkedHashSet<>(incomingKeys)));
                session.requiresPhoto = false;
            }

            String userMessage = (request.getMessage() != null && !request.getMessage().isBlank())
                    ? request.getMessage().trim()
                    : (!incomingKeys.isEmpty() ? "I attached photo evidence for the complaint." : "");

            if (userMessage.isBlank()) {
                return buildResponse(sessionId, session,
                        "Please share what civic issue or Bengaluru municipal question you need help with.",
                        null, List.of(), List.of(), Map.of());
            }

            List<AgentTool> tools = buildCitizenTools(sessionId, session);
            CitizenSession finalSessionRef = session;
            LangGraphReactEngine.ExecutionOutcome outcome = reactEngine.runTurn(
                    userMessage,
                    session,
                    () -> buildCitizenSystemPrompt(finalSessionRef),
                    tools);

            if (!outcome.success()) {
                return buildResponse(sessionId, session, outcome.reply(), outcome.errorMessage(),
                        outcome.toolsCalled(), outcome.toCitationMaps(), outcome.toTokenMetricsMap());
            }

            return buildResponse(sessionId, session, outcome.reply(), null,
                    outcome.toolsCalled(), outcome.toCitationMaps(), outcome.toTokenMetricsMap());
        }
    }

    public boolean isSessionOwnedBy(String sessionId, Long userId) {
        CitizenSession existing = sessionStore.getIfPresent(sessionId);
        return existing == null || existing.getOwnerUserId() == null || existing.getOwnerUserId().equals(userId);
    }

    public boolean claimSessionOwner(String sessionId, Long userId) {
        CitizenSession existing = sessionStore.getIfPresent(sessionId);
        return existing == null || existing.claimOrVerifyOwner(userId);
    }

    public void clearSession(String sessionId) {
        sessionStore.clear(sessionId);
    }

    private ChatResponseDto buildResponse(
            String sessionId,
            CitizenSession session,
            String replyText,
            String errorMessage,
            List<String> toolsCalled,
            List<Map<String, String>> citations,
            Map<String, Integer> tokenMetrics) {
        ChatResponseDto res = new ChatResponseDto();
        res.setSessionId(sessionId);
        res.setReplyText(replyText);
        res.setErrorMessage(errorMessage);
        res.setActiveAgent("CITIZEN_LANGGRAPH_REACT");
        res.setPersona("RESIDENT");
        res.setDraft(copyDraft(session.draft));
        res.setNearbyCandidates(new ArrayList<>(session.nearbyCandidates));
        res.setTrackingNumber(session.trackingNumber);
        res.setCreatedIssueId(session.createdIssueId);
        res.setComplete(session.complete);
        res.setRequiresConfirmation(session.requiresConfirmation);
        res.setRequiresPhoto(session.requiresPhoto);
        res.setToolsCalled(toolsCalled != null ? new ArrayList<>(toolsCalled) : List.of());
        res.setCitations(citations != null ? new ArrayList<>(citations) : List.of());
        res.setTokenMetrics(tokenMetrics != null ? new LinkedHashMap<>(tokenMetrics) : Map.of());
        return res;
    }

    private List<AgentTool> buildCitizenTools(String sessionId, CitizenSession session) {
        List<AgentTool> tools = new ArrayList<>();

        tools.addAll(AgentTool.createGoalLifecycleTools(
                session,
                () -> {
                    if (session.hasOpenComplaintDraft()) {
                        return "An active civic complaint draft is still open and has NOT been submitted or resolved by upvoting yet. Complete submission, upvote, or call cancel_active_goal only if explicitly cancelled.";
                    }
                    return null;
                },
                session::resetDraftOnly));

        tools.add(AgentTool.of(
                "get_categories",
                "Fetch the official list of civic issue categories (category_id, category_code, name, departmentCode) supported by CityReporter.",
                Map.of(),
                List.of(),
                args -> fetchCategoriesResult()));

        tools.add(AgentTool.of(
                "set_issue_draft",
                "Create or update the active civic complaint draft fields (title, description, category_id, category_code, category_name, department_code, priority, address_text, clear_attachments). Call get_categories first if you do not know exact category_id/category_code.",
                Map.ofEntries(
                        Map.entry("title", AgentTool.strProp("Concise complaint title")),
                        Map.entry("description", AgentTool.strProp("Detailed factual description of the civic problem")),
                        Map.entry("category_id", AgentTool.intProp("Numeric category ID from get_categories")),
                        Map.entry("category_code", AgentTool.strProp("Category code e.g. ROADS_POTHOLE, ELEC_LIGHT, SANI_GARBAGE, WATER_DRAIN")),
                        Map.entry("category_name", AgentTool.strProp("Human-readable category name")),
                        Map.entry("department_code", AgentTool.strProp("Municipal department code e.g. ROADS, ELEC, SANI, WATER")),
                        Map.entry("priority", AgentTool.strProp("Priority level: LOW, MEDIUM, HIGH, or CRITICAL")),
                        Map.entry("address_text", AgentTool.strProp("Human-readable address or landmark in Bengaluru")),
                        Map.entry("clear_attachments", AgentTool.boolProp("Optional boolean: set true only if the citizen explicitly asks to remove or replace existing uploaded photo attachments before uploading a new one"))),
                List.of(),
                args -> handleSetIssueDraft(session, args)));

        tools.add(AgentTool.of(
                "resolve_and_validate_location",
                "Resolve a Bengaluru street, area, or landmark text query to coordinates OR validate provided latitude/longitude against Bengaluru boundaries and lake/water-body zones.",
                Map.of(
                        "location_query", AgentTool.strProp("Street, neighborhood, or landmark in Bengaluru to geocode"),
                        "latitude", AgentTool.numProp("Optional explicit latitude"),
                        "longitude", AgentTool.numProp("Optional explicit longitude")),
                List.of(),
                args -> handleResolveLocation(session, args)));

        tools.add(AgentTool.of(
                "check_nearby_duplicates",
                "Search for existing nearby civic reports around the draft coordinates for the draft category so duplicates can be upvoted instead of re-filed.",
                Map.of("radius_meters", AgentTool.numProp("Search radius in meters (default 300.0)")),
                List.of(),
                args -> handleCheckDuplicates(session, args)));

        tools.add(AgentTool.of(
                "prepare_confirmation_card",
                "Validate that every required complaint field (title, description, category_id, valid Bengaluru coordinates, photo attachment, and nearby duplicate check) is complete and prepare the UI confirmation card.",
                Map.of(),
                List.of(),
                args -> handlePrepareConfirmationCard(session)));

        tools.add(AgentTool.of(
                "submit_civic_complaint",
                "Submit the finalized civic complaint draft to CityReporter backend. Only call AFTER photo is attached, duplicates are checked, and the citizen has confirmed submission (or explicitly approved submitting).",
                Map.of(),
                List.of(),
                args -> handleSubmitComplaint(sessionId, session)));

        tools.add(AgentTool.of(
                "upvote_existing_issue",
                "Upvote an existing nearby civic issue instead of filing a duplicate complaint.",
                Map.of("issue_id", AgentTool.intProp("Existing issue ID to upvote")),
                List.of("issue_id"),
                args -> handleUpvoteIssue(session, args)));

        tools.add(AgentTool.of(
                "get_my_reported_issues",
                "Fetch the authenticated citizen's own reported civic complaints and their current statuses. Blocked if another goal with an open draft is currently IN_PROGRESS.",
                Map.of(),
                List.of(),
                args -> handleGetMyIssues(session)));

        tools.add(AgentTool.createSearchKnowledgeTool(ragService));

        tools.add(AgentTool.of(
                "get_user_profile",
                "Inspect the current citizen's authentication state, name, role, email, and whether request GPS coordinates are available.",
                Map.of(),
                List.of(),
                args -> {
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("authenticated", session.authToken != null && !session.authToken.isBlank());
                    out.put("user_name", session.userName != null ? session.userName : "Citizen");
                    out.put("user_role", session.userRole != null ? session.userRole : "GUEST");
                    out.put("user_email", session.userEmail != null ? session.userEmail : "");
                    out.put("has_request_gps", session.requestLat != null && session.requestLon != null);
                    return out;
                }));

        return tools;
    }

    private List<Map<String, Object>> getCatalogCategories() {
        List<Map<String, Object>> live = backendClient.getCategories();
        if (live != null && !live.isEmpty()) {
            return live;
        }
        return List.of(
                Map.of("id", 1, "code", "ROADS_POTHOLE", "name", "Potholes & Road Damage", "departmentCode", "ROADS"),
                Map.of("id", 2, "code", "ELEC_LIGHT", "name", "Streetlights & Electrical", "departmentCode", "ELEC"),
                Map.of("id", 3, "code", "SANI_GARBAGE", "name", "Garbage & Sanitation", "departmentCode", "SANI"),
                Map.of("id", 4, "code", "WATER_DRAIN", "name", "Water Supply & Drainage", "departmentCode", "WATER"));
    }

    private Map<String, Object> fetchCategoriesResult() {
        List<Map<String, Object>> live = backendClient.getCategories();
        boolean fromBackend = live != null && !live.isEmpty();
        return Map.of(
                "success", true,
                "source", fromBackend ? "backend" : "fallback_catalog",
                "categories", fromBackend ? live : getCatalogCategories());
    }

    private Map<String, Object> handleSetIssueDraft(CitizenSession session, Map<String, Object> args) {
        IssueDraftDto draft = session.draft;

        String title = AgentTool.strArg(args, "title");
        String description = AgentTool.strArg(args, "description");
        Integer categoryId = AgentTool.intArg(args, "category_id");
        String categoryCode = AgentTool.strArg(args, "category_code");
        String categoryName = AgentTool.strArg(args, "category_name");
        String departmentCode = AgentTool.strArg(args, "department_code");
        String priority = AgentTool.strArg(args, "priority");
        String addressText = AgentTool.strArg(args, "address_text");

        Integer nextCatId = categoryId != null ? categoryId : draft.getCategoryId();
        String nextCatCode = categoryCode != null ? categoryCode.toUpperCase() : draft.getCategoryCode();
        String nextCatName = categoryName != null ? categoryName : draft.getCategoryName();
        String nextDeptCode = departmentCode != null ? departmentCode.toUpperCase() : draft.getDepartmentCode();

        // Enrich metadata dynamically when only category_id was provided so water-body checks always apply
        if (nextCatId != null && (nextCatCode == null || nextDeptCode == null)) {
            for (Map<String, Object> cat : getCatalogCategories()) {
                Object idVal = cat.get("id");
                if (idVal != null && String.valueOf(nextCatId).equals(String.valueOf(idVal))) {
                    if (nextCatCode == null && cat.get("code") != null) {
                        nextCatCode = String.valueOf(cat.get("code")).toUpperCase();
                    }
                    if (nextCatName == null && cat.get("name") != null) {
                        nextCatName = String.valueOf(cat.get("name"));
                    }
                    if (nextDeptCode == null && cat.get("departmentCode") != null) {
                        nextDeptCode = String.valueOf(cat.get("departmentCode")).toUpperCase();
                    } else if (nextDeptCode == null && cat.get("department") != null) {
                        nextDeptCode = String.valueOf(cat.get("department")).toUpperCase();
                    }
                    break;
                }
            }
        }

        // Validate water-body incompatibility BEFORE mutating draft state
        if (draft.getLatitude() != null && draft.getLongitude() != null
                && BengaluruGeography.isCategoryIncompatibleWithWater(nextCatCode, nextCatName, nextDeptCode)) {
            var waterBodyOpt = BengaluruGeography.findWaterBodyAt(draft.getLatitude(), draft.getLongitude());
            if (waterBodyOpt.isPresent()) {
                String wbName = waterBodyOpt.get().name();
                return Map.of(
                        "success", false,
                        "error", "WATER_BODY_INCOMPATIBLE",
                        "water_body", wbName,
                        "message", "Draft coordinates fall inside " + wbName + ", which is incompatible with "
                                + (nextCatCode != null ? nextCatCode : nextCatName),
                        "draft", draftToMap(draft));
            }
        }

        if (categoryId != null && !categoryId.equals(draft.getCategoryId())) {
            draft.setCategoryId(categoryId);
            session.duplicateChecked = false;
            session.nearbyCandidates = new ArrayList<>();
            session.requiresConfirmation = false;
        }
        if (nextCatCode != null) draft.setCategoryCode(nextCatCode);
        if (nextCatName != null) draft.setCategoryName(nextCatName);
        if (nextDeptCode != null) draft.setDepartmentCode(nextDeptCode);
        if (title != null) draft.setTitle(title);
        if (description != null) draft.setDescription(description);
        if (priority != null) {
            String upper = priority.toUpperCase();
            if (List.of("LOW", "MEDIUM", "HIGH", "CRITICAL").contains(upper)) {
                draft.setPriority(upper);
            }
        }
        if (addressText != null) draft.setAddressText(addressText);
        Boolean clearAttachments = AgentTool.boolArg(args, "clear_attachments");
        if (Boolean.TRUE.equals(clearAttachments)) {
            draft.setAttachmentKeys(new ArrayList<>());
            session.requiresPhoto = true;
            session.requiresConfirmation = false;
        }

        return Map.of("success", true, "draft", draftToMap(draft));
    }

    private Map<String, Object> handleResolveLocation(CitizenSession session, Map<String, Object> args) {
        String query = AgentTool.strArg(args, "location_query");
        Double lat = AgentTool.numArg(args, "latitude");
        Double lon = AgentTool.numArg(args, "longitude");

        GeocodingService.GeocodeResult geo;
        if (lat != null && lon != null) {
            geo = geocodingService.reverseGeocode(lat, lon);
        } else if (query != null) {
            geo = geocodingService.forwardGeocode(query);
        } else if (session.requestLat != null && session.requestLon != null) {
            lat = session.requestLat;
            lon = session.requestLon;
            geo = geocodingService.reverseGeocode(lat, lon);
        } else if (session.requestAddressText != null) {
            query = session.requestAddressText;
            geo = geocodingService.forwardGeocode(query);
        } else {
            return Map.of(
                    "success", false,
                    "error", "LOCATION_INPUT_REQUIRED",
                    "message", "Provide either a Bengaluru street/landmark location_query or latitude/longitude coordinates.");
        }

        Double resolvedLat = geo.latitude() != null ? geo.latitude() : lat;
        Double resolvedLon = geo.longitude() != null ? geo.longitude() : lon;

        if (!geo.isWithinBengaluru() || resolvedLat == null || resolvedLon == null) {
            return Map.of(
                    "success", false,
                    "error", "OUTSIDE_BENGALURU",
                    "resolved_address", geo.addressText() != null ? geo.addressText() : (query != null ? query : ""),
                    "message", "Location could not be verified inside Bengaluru city service limits (BBMP/BESCOM/BWSSB).");
        }

        if (geo.waterBody() != null && BengaluruGeography.isCategoryIncompatibleWithWater(
                session.draft.getCategoryCode(), session.draft.getCategoryName(), session.draft.getDepartmentCode())) {
            return Map.of(
                    "success", false,
                    "error", "WATER_BODY_CONFLICT",
                    "water_body", geo.waterBody(),
                    "message", "Resolved coordinates fall inside water body " + geo.waterBody()
                            + ", which conflicts with category " + session.draft.getCategoryCode());
        }

        session.draft.setLatitude(resolvedLat);
        session.draft.setLongitude(resolvedLon);
        String resolvedText = (geo.addressText() != null && !geo.addressText().isBlank())
                ? geo.addressText()
                : (session.requestAddressText != null ? session.requestAddressText : query);
        if (resolvedText != null) {
            session.draft.setAddressText(resolvedText);
        }
        session.duplicateChecked = false;
        session.nearbyCandidates = new ArrayList<>();
        session.requiresConfirmation = false;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("latitude", resolvedLat);
        out.put("longitude", resolvedLon);
        out.put("address_text", session.draft.getAddressText());
        out.put("suburb", geo.suburb() != null ? geo.suburb() : "");
        out.put("source", geo.source());
        return out;
    }

    private Map<String, Object> handleCheckDuplicates(CitizenSession session, Map<String, Object> args) {
        if (session.draft.getLatitude() == null || session.draft.getLongitude() == null) {
            return Map.of("success", false, "error", "Resolve valid Bengaluru coordinates first before checking nearby duplicates.");
        }
        if (session.draft.getCategoryId() == null) {
            return Map.of("success", false, "error", "Set category_id in the draft first before checking nearby duplicates.");
        }

        Double radiusArg = AgentTool.numArg(args, "radius_meters");
        if (radiusArg != null && radiusArg <= 0) {
            return Map.of("success", false, "error", "radius_meters must be a positive number in meters.");
        }
        double radius = radiusArg != null ? radiusArg : 300.0;

        boolean viaMcp = mcpClient != null && mcpClient.isEnabled();
        try {
            List<Map<String, Object>> candidates = viaMcp
                    ? mcpClient.checkNearbyDuplicates(
                            session.draft.getLatitude(), session.draft.getLongitude(),
                            session.draft.getCategoryId(), radius, session.authToken)
                    : backendClient.checkNearbyDuplicates(
                            session.draft.getLatitude(), session.draft.getLongitude(),
                            session.draft.getCategoryId(), radius, session.authToken);

            session.duplicateChecked = true;
            session.nearbyCandidates = candidates != null ? new ArrayList<>(candidates) : new ArrayList<>();

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("tool_tag", viaMcp ? "mcp:check_nearby_duplicates" : "rest:check_nearby_duplicates");
            out.put("duplicate_count", session.nearbyCandidates.size());
            out.put("nearby_candidates", session.nearbyCandidates);
            return out;
        } catch (Exception e) {
            session.duplicateChecked = false;
            return Map.of(
                    "success", false,
                    "error", "DUPLICATE_CHECK_FAILED",
                    "message", "Could not verify nearby duplicates from backend: " + e.getMessage());
        }
    }

    private Map<String, Object> handlePrepareConfirmationCard(CitizenSession session) {
        List<String> missing = collectMissingSubmissionRequirements(session);
        boolean hasPhoto = session.draft.getAttachmentKeys() != null && !session.draft.getAttachmentKeys().isEmpty();
        session.requiresPhoto = !hasPhoto;

        if (!missing.isEmpty()) {
            session.requiresConfirmation = false;
            return Map.of(
                    "success", false,
                    "confirmation_ready", false,
                    "missing_requirements", missing,
                    "requires_photo", session.requiresPhoto,
                    "draft", draftToMap(session.draft));
        }

        session.requiresConfirmation = true;
        session.requiresPhoto = false;
        return Map.of(
                "success", true,
                "confirmation_ready", true,
                "draft", draftToMap(session.draft),
                "message", "All requirements satisfied. Present the summary and ask the citizen to confirm submission.");
    }

    private Map<String, Object> handleSubmitComplaint(String sessionId, CitizenSession session) {
        if (session.authToken == null || session.authToken.isBlank()) {
            return Map.of(
                    "success", false,
                    "error", "AUTH_REQUIRED",
                    "message", "Citizen must be logged in to submit a civic complaint.");
        }

        List<String> missing = collectMissingSubmissionRequirements(session);
        if (!missing.isEmpty()) {
            session.requiresPhoto = session.draft.getAttachmentKeys() == null || session.draft.getAttachmentKeys().isEmpty();
            return Map.of(
                    "success", false,
                    "error", "MISSING_REQUIREMENTS",
                    "missing_requirements", missing,
                    "requires_photo", session.requiresPhoto,
                    "message", "Cannot submit until missing items are completed: " + String.join(", ", missing));
        }

        if (session.draft.getTitle() == null || session.draft.getTitle().isBlank()) {
            String desc = session.draft.getDescription();
            session.draft.setTitle(desc.length() > 75 ? desc.substring(0, 75) + "..." : desc);
        }
        if (session.draft.getPriority() == null || session.draft.getPriority().isBlank()) {
            session.draft.setPriority("MEDIUM");
        }

        boolean viaMcp = mcpClient != null && mcpClient.isEnabled();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", session.draft.getTitle());
        payload.put("description", session.draft.getDescription());
        payload.put("categoryId", session.draft.getCategoryId());
        payload.put("priority", session.draft.getPriority());
        payload.put("latitude", session.draft.getLatitude());
        payload.put("longitude", session.draft.getLongitude());
        payload.put("addressText", session.draft.getAddressText() != null ? session.draft.getAddressText() : "Bengaluru");
        payload.put("attachmentKeys", session.draft.getAttachmentKeys());

        Map<String, Object> result = viaMcp
                ? mcpClient.submitCivicComplaint(payload, session.authToken)
                : backendClient.createIssue(payload, session.authToken);

        boolean failed = result == null || result.isEmpty()
                || Boolean.FALSE.equals(result.get("success"))
                || result.get("error") != null;
        if (failed) {
            String err = result != null ? String.valueOf(result.getOrDefault("error", "Backend submission failed")) : "No response from backend";
            return Map.of("success", false, "error", err);
        }

        String tracking = result.get("trackingNumber") != null ? String.valueOf(result.get("trackingNumber")) : "CR-PENDING";
        Integer createdId = null;
        if (result.get("id") instanceof Number n) {
            createdId = n.intValue();
        } else if (result.get("id") != null) {
            try {
                createdId = Integer.parseInt(String.valueOf(result.get("id")));
            } catch (NumberFormatException ignored) {
            }
        }

        session.complete = true;
        session.requiresConfirmation = false;
        session.requiresPhoto = false;
        session.trackingNumber = tracking;
        session.createdIssueId = createdId;
        session.markGoalAchieved();

        try {
            Map<String, Object> auditPayload = new LinkedHashMap<>();
            auditPayload.put("sessionId", sessionId);
            auditPayload.put("userEmail", session.userEmail != null ? session.userEmail : session.userName);
            auditPayload.put("userMessage", session.getActiveGoal() != null ? session.getActiveGoal() : "Civic complaint submitted");
            auditPayload.put("assistantMessage", "Submitted complaint " + tracking);
            auditPayload.put("activeAgent", "CITIZEN_LANGGRAPH_REACT");
            auditPayload.put("toolsCalled", List.of("submit_civic_complaint"));
            if (createdId != null) {
                auditPayload.put("issueId", createdId);
            }
            backendClient.saveChatTurn(auditPayload, session.authToken);
        } catch (Exception e) {
            log.debug("Non-fatal chat audit save skipped: {}", e.getMessage());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("tool_tag", viaMcp ? "mcp:submit_civic_complaint" : "rest:create_issue");
        out.put("trackingNumber", tracking);
        if (createdId != null) {
            out.put("issueId", createdId);
        }
        out.put("goal_status", GoalStatus.ACHIEVED.name());
        return out;
    }

    private Map<String, Object> handleUpvoteIssue(CitizenSession session, Map<String, Object> args) {
        Integer issueId = AgentTool.intArg(args, "issue_id");
        if (issueId == null) {
            return Map.of("success", false, "error", "issue_id is required to upvote");
        }
        if (session.authToken == null || session.authToken.isBlank()) {
            return Map.of("success", false, "error", "AUTH_REQUIRED", "message", "Citizen must be logged in to upvote.");
        }

        boolean viaMcp = mcpClient != null && mcpClient.isEnabled();
        Map<String, Object> voteRes = viaMcp
                ? mcpClient.upvoteCivicIssueDetails(issueId, session.authToken)
                : backendClient.toggleUpvoteDetails(issueId, session.authToken);

        boolean ok = Boolean.TRUE.equals(voteRes.get("success"));
        if (ok) {
            session.complete = true;
            session.requiresConfirmation = false;
            session.requiresPhoto = false;
            session.markGoalAchieved();
            Map<String, Object> out = new LinkedHashMap<>(voteRes);
            out.put("tool_tag", viaMcp ? "mcp:upvote_civic_issue" : "rest:toggle_upvote");
            out.put("issueId", issueId);
            out.put("goal_status", GoalStatus.ACHIEVED.name());
            return out;
        }
        return Map.of(
                "success", false,
                "error", voteRes.getOrDefault("error", "Upvote failed for issue #" + issueId));
    }

    private Map<String, Object> handleGetMyIssues(CitizenSession session) {
        if (session.getGoalStatus() == GoalStatus.IN_PROGRESS && session.hasOpenComplaintDraft()) {
            return Map.of(
                    "success", false,
                    "error", "GOAL_LOCKED",
                    "active_goal", session.getActiveGoal() != null ? session.getActiveGoal() : "Complete active civic complaint",
                    "message", "Finish or submit the open civic complaint before checking reported issues.");
        }
        if (session.authToken == null || session.authToken.isBlank()) {
            return Map.of("success", false, "error", "AUTH_REQUIRED", "message", "Citizen must log in first to inspect reported issues.");
        }

        boolean viaMcp = mcpClient != null && mcpClient.isEnabled();
        List<Map<String, Object>> issues = viaMcp
                ? mcpClient.getMyReportedIssues(session.authToken)
                : backendClient.getMyReports(session.authToken);

        return Map.of(
                "success", true,
                "tool_tag", viaMcp ? "mcp:get_my_reported_issues" : "rest:get_my_reports",
                "count", issues != null ? issues.size() : 0,
                "issues", issues != null ? issues : List.of());
    }

    private List<String> sanitizeKeys(List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<String> clean = new ArrayList<>();
        for (String key : raw) {
            if (key != null && !key.isBlank()) {
                clean.add(key.trim());
            }
        }
        return clean;
    }

    private List<String> collectMissingSubmissionRequirements(CitizenSession session) {
        List<String> missing = new ArrayList<>();
        IssueDraftDto d = session.draft;
        if (d.getCategoryId() == null) {
            missing.add("CATEGORY (call get_categories and set_issue_draft)");
        }
        if (d.getDescription() == null || d.getDescription().trim().length() < 10) {
            missing.add("DESCRIPTION (set_issue_draft with >= 10 characters)");
        }
        if (d.getTitle() != null && !d.getTitle().isBlank() && d.getTitle().trim().length() < 5) {
            missing.add("TITLE (must be >= 5 characters)");
        }
        if (d.getLatitude() == null || d.getLongitude() == null) {
            missing.add("BENGALURU_COORDINATES (resolve_and_validate_location)");
        } else if (BengaluruGeography.isCategoryIncompatibleWithWater(
                d.getCategoryCode(), d.getCategoryName(), d.getDepartmentCode())) {
            var wb = BengaluruGeography.findWaterBodyAt(d.getLatitude(), d.getLongitude());
            if (wb.isPresent()) {
                missing.add("VALID_NON_LAKE_COORDINATES (conflict with " + wb.get().name() + ")");
            }
        }
        if (!session.duplicateChecked) {
            missing.add("DUPLICATE_CHECK (check_nearby_duplicates)");
        }
        if (sanitizeKeys(d.getAttachmentKeys()).isEmpty()) {
            missing.add("PHOTO_EVIDENCE (ask user to attach/upload photo)");
        }
        return missing;
    }

    private Map<String, Object> draftToMap(IssueDraftDto d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", d.getTitle());
        m.put("description", d.getDescription());
        m.put("category_id", d.getCategoryId());
        m.put("category_code", d.getCategoryCode());
        m.put("category_name", d.getCategoryName());
        m.put("department_code", d.getDepartmentCode());
        m.put("priority", d.getPriority());
        m.put("latitude", d.getLatitude());
        m.put("longitude", d.getLongitude());
        m.put("address_text", d.getAddressText());
        m.put("attachment_count", d.getAttachmentKeys() != null ? d.getAttachmentKeys().size() : 0);
        return m;
    }

    private IssueDraftDto copyDraft(IssueDraftDto src) {
        if (src == null) return new IssueDraftDto();
        IssueDraftDto copy = new IssueDraftDto();
        copy.setTitle(src.getTitle());
        copy.setDescription(src.getDescription());
        copy.setCategoryId(src.getCategoryId());
        copy.setCategoryCode(src.getCategoryCode());
        copy.setCategoryName(src.getCategoryName());
        copy.setDepartmentCode(src.getDepartmentCode());
        copy.setPriority(src.getPriority());
        copy.setLatitude(src.getLatitude());
        copy.setLongitude(src.getLongitude());
        copy.setAddressText(src.getAddressText());
        if (src.getAttachmentKeys() != null) {
            copy.setAttachmentKeys(new ArrayList<>(src.getAttachmentKeys()));
        }
        return copy;
    }

    private String buildCitizenSystemPrompt(CitizenSession session) {
        IssueDraftDto d = session.draft;
        boolean hasPhoto = d.getAttachmentKeys() != null && !d.getAttachmentKeys().isEmpty();
        boolean hasAuth = session.authToken != null && !session.authToken.isBlank();

        return """
                You are the Bengaluru Civic AI Assistant (CityReporter), running inside a LangGraph tool-calling agent loop.
                You MUST drive all reasoning, clarification, lookups, validation, and actions purely by calling your tools and observing their JSON outputs. Never fabricate backend results, tracking numbers, categories, or coordinates.

                === CORE OPERATING RULES ===
                1. GOAL LIFECYCLE & STRICT GOAL LOCK:
                   - If goal_status is NONE, call `set_active_goal` FIRST before calling any domain tool.
                   - While goal_status is IN_PROGRESS, you MUST stay strictly locked on `active_goal`.
                   - NEVER accept, start, or execute a new/unrelated goal while `goal_status` is IN_PROGRESS. Politely remind the user what active goal is still open and what is needed to complete it. ONLY call `cancel_active_goal` if the user EXPLICITLY asks to cancel, discard, or abandon the active task.
                   - When the goal is fulfilled (after tool calls succeed), call `mark_goal_achieved` BEFORE giving your final answer (unless `submit_civic_complaint` or `upvote_existing_issue` already set ACHIEVED).

                2. FILING A CIVIC COMPLAINT (WHEN USER WANTS TO REPORT AN ISSUE):
                   - Determine category dynamically via `get_categories` -> save details with `set_issue_draft`.
                   - Resolve and validate Bengaluru coordinates via `resolve_and_validate_location`. If outside Bengaluru or inside an incompatible lake/water body, explain why and ask for a valid Bengaluru location.
                   - Once coordinates & category are known, call `check_nearby_duplicates`. If matching nearby issues appear, show them clearly so the user can choose to upvote one with `upvote_existing_issue` OR continue filing a new complaint.
                   - MANDATORY PHOTO REQUIREMENT: A new civic complaint CANNOT be submitted without photo evidence (`has_photo: true`). If `has_photo` is `false`, clearly ask the citizen to upload a photo using the upload button — do NOT call `submit_civic_complaint` without a photo. If the citizen explicitly asks to change or remove the attached photo, call `set_issue_draft` with `clear_attachments: true` and ask them to upload the replacement photo.
                   - Once category, description, valid Bengaluru location, duplicate check, AND photo (`has_photo: true`) are ready, call `prepare_confirmation_card` and ask the user to confirm submission — OR if the user has already explicitly confirmed submission after the card/summary was presented, call `submit_civic_complaint`.

                3. ANSWERING MUNICIPAL QUESTIONS / CHECKING MY ISSUES / UPVOTING:
                   - For civic rules, BBMP/BESCOM/BWSSB guidelines, SLAs, helplines: call `search_civic_knowledge`, answer concisely from the retrieved sources, and call `mark_goal_achieved`.
                   - For checking the citizen's existing reports: call `get_my_reported_issues`, summarize cleanly, and call `mark_goal_achieved`.
                   - For upvoting an existing issue: call `upvote_existing_issue`.
                   - If a user sends something outside Bengaluru civic assistance when goal_status is NONE, decline politely without keeping an open active goal.

                === [LIVE SESSION STATE] ===
                - goal_status: %s
                - active_goal: %s
                - user_authenticated: %s (name: %s, role: %s)
                - draft.title: %s
                - draft.description: %s
                - draft.category_id: %s (code: %s)
                - draft.priority: %s
                - draft.address_text: %s
                - draft.coords: (%s, %s)
                - has_photo: %s (attachments: %d)
                - duplicate_checked: %s (nearby_candidates_count: %d)
                - requires_confirmation: %s
                - request_gps: (%s, %s)
                """.formatted(
                session.getGoalStatus(),
                session.getActiveGoal() != null ? session.getActiveGoal() : "none",
                hasAuth,
                session.userName != null ? session.userName : "Guest",
                session.userRole != null ? session.userRole : "GUEST",
                d.getTitle(),
                d.getDescription(),
                d.getCategoryId(),
                d.getCategoryCode(),
                d.getPriority(),
                d.getAddressText(),
                d.getLatitude(),
                d.getLongitude(),
                hasPhoto,
                d.getAttachmentKeys() != null ? d.getAttachmentKeys().size() : 0,
                session.duplicateChecked,
                session.nearbyCandidates.size(),
                session.requiresConfirmation,
                session.requestLat,
                session.requestLon);
    }
}
