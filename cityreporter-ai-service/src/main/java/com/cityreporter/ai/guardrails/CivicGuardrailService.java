package com.cityreporter.ai.guardrails;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class CivicGuardrailService {

    private static final Logger log = LoggerFactory.getLogger(CivicGuardrailService.class);

    public static final String CIVIC_GUARDRAIL_MESSAGE =
            "🏛️ **Bengaluru Civic Assistant — Domain Boundary Notice**\n\n" +
            "Namaskara! I am dedicated exclusively to assisting citizens and city administrative officers " +
            "with municipal civic issues and public infrastructure maintenance across Bengaluru.\n\n" +
            "I can only help you with:\n" +
            "• 🛣️ **Roads & Infrastructure**: Potholes, damaged footpaths, crater repairs, resurfacing (BBMP Public Works)\n" +
            "• 💡 **Streetlights & Electrical Safety**: Non-working lamps, dark stretches, dangling wires, sparking (BESCOM)\n" +
            "• 🗑️ **Solid Waste & Sanitation**: Garbage dumps, unsegregated waste, illegal debris/C&D fines (BBMP Sanitation)\n" +
            "• 🚰 **Water & Drainage**: Feeder pipe bursts, sewage overflow, missing/broken manholes (BWSSB)\n" +
            "• 📋 **Municipal Inquiries**: Citizen charters, resolution SLAs, bylaws, 24x7 helplines (1912 / 1916), ticket tracking\n\n" +
            "Your query appears to be outside Bengaluru municipal civic services. " +
            "Please let me know if you would like to report a public infrastructure issue, track a ticket, or inquire about municipal guidelines in Bengaluru!";

    public static final String ADMIN_GUARDRAIL_MESSAGE =
            "🏛️ **BBMP Executive Operations Copilot — Administrative Scope Notice**\n\n" +
            "I am strictly configured to act as the **Bengaluru Municipal Executive Operations AI Copilot**.\n" +
            "I only assist municipal administrators with official civic governance, SLA auditing, and operations management.\n\n" +
            "**My Assigned Capabilities:**\n" +
            "• 📊 **Citywide Grievance Analytics**: Complaint volumes, SLA adherence, and department performance (type **\"dashboard\"** or **\"analytics\"**)\n" +
            "• ⚠️ **SLA Auditing & Breaches**: Identifying overdue tickets and Citizen Charter violations (type **\"overdue issues\"**)\n" +
            "• 📥 **Triage & Backlog Management**: Reviewing unassigned complaints awaiting dispatch (type **\"unassigned issues\"**)\n" +
            "• 🎯 **Dispatch & Assignments**: Assigning unassigned complaints to field technicians (e.g. **\"assign ticket #14 to Robert Vance\"**)\n" +
            "• 👥 **Municipal Staff Directory**: Checking officer availability and contact rosters (type **\"show staff directory\"**)\n" +
            "• 📋 **Municipal Governance & Bylaws**: Inquiring about BBMP bylaws, NGT buffer zones, and civic SLAs\n\n" +
            "I cannot answer general knowledge, software programming, academic, or unrelated questions. " +
            "Please enter a municipal command or ask about city administration and civic infrastructure.";

    public static final String STAFF_GUARDRAIL_MESSAGE =
            "👷 **Bengaluru Municipal Field Operations Copilot — Scope Notice**\n\n" +
            "I am strictly configured to assist municipal field technicians with on-ground infrastructure repairs and ticket management.\n\n" +
            "**My Assigned Capabilities:**\n" +
            "• 📋 **View Assigned Work**: Type **\"my tasks\"** to inspect active tickets\n" +
            "• 📥 **Department Queue**: Type **\"department tasks\"** to claim pending repairs\n" +
            "• ✋ **Claim Ticket**: Type **\"claim ticket #<id>\"**\n" +
            "• 🚀 **Update Status**: Type **\"mark #<id> in progress\"** or **\"resolve #<id>\"**\n" +
            "• ⚠️ **SLA Warnings**: Type **\"overdue\"** to see tickets nearing charter breach\n" +
            "• 🛠️ **Repair SOPs**: Ask technical engineering SOPs for potholes, electrical lines, water pipes, or waste clearing\n\n" +
            "I cannot answer general programming, trivia, or non-field questions.";

    // Out-of-domain patterns (Regex case-insensitive)
    private static final List<Pattern> EXPLICIT_OUT_OF_DOMAIN_PATTERNS = List.of(
            // Software Engineering / Programming
            Pattern.compile("\\bspring\\s*boot\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bspringboot\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bspring\\s+framework\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bspring\\s+security\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bspring\\s+(mvc|data|cloud|batch|ai)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\s*what\\s+is\\s+spring\\??\\s*$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\s*explain\\s+spring\\??\\s*$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^\\s*spring\\??\\s*$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(what|explain|tell\\s+me\\s+about|how\\s+to\\s+use)\\s+(is\\s+)?(spring|java|python|javascript|typescript|c\\+\\+|golang|rust|php|ruby|swift|kotlin|c#|html|css|sql|react|angular|vue)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(write|create|debug|generate)\\s+(a\\s+)?(code|script|program|function|algorithm|class|api|regex)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(docker|kubernetes|k8s|terraform|ansible|jenkins|ci[/-]?cd|aws|azure|gcp|git\\s+(commit|push|pull|merge|rebase))\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(sql\\s+query|select\\s+\\*\\s+from|mongodb|postgres|postgresql|mysql|redis|database\\s+schema)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(binary\\s+search|leetcode|data\\s+structure|recursion|dynamic\\s+programming|sorting\\s+algorithm)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(machine\\s+learning|deep\\s+learning|neural\\s+network|chatgpt|openai|claude|gemini\\s+api\\s+key)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(dependency\\s+injection|inversion\\s+of\\s+control|ioc\\s+container|autowired|bean\\s+lifecycle)\\b", Pattern.CASE_INSENSITIVE),

            // Academics / Science / History
            Pattern.compile("\\b(photosynthesis|quantum\\s+physics|theory\\s+of\\s+relativity|pythagor(as|ean)|solar\\s+system|black\\s+hole|speed\\s+of\\s+light)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(who\\s+is\\s+the\\s+president\\s+of|who\\s+is\\s+the\\s+prime\\s+minister\\s+of|capital\\s+of)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(who\\s+was\\s+albert\\s+einstein|who\\s+was\\s+isaac\\s+newton|world\\s+war\\s+(1|2|i|ii))\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(who\\s+is\\s+elon\\s+musk|who\\s+is\\s+bill\\s+gates|who\\s+is\\s+mark\\s+zuckerberg)\\b", Pattern.CASE_INSENSITIVE),

            // Sports & Entertainment
            Pattern.compile("\\b(cricket|ipl|world\\s+cup|fifa|football|premier\\s+league|nba|tennis|olympics)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(virat\\s+kohli|ms\\s+dhoni|rohit\\s+sharma|messi|ronaldo|sachin\\s+tendulkar)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(bollywood|hollywood|netflix|movie\\s+review|box\\s+office|celebrity|oscar\\s+awards)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(lyrics\\s+of|song\\s+by|who\\s+sang|music\\s+album)\\b", Pattern.CASE_INSENSITIVE),

            // Creative Writing & Cooking
            Pattern.compile("\\b(tell\\s+me\\s+a\\s+joke|make\\s+me\\s+laugh|funny\\s+joke)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(write\\s+(a\\s+)?(poem|song|story|essay|novel|riddle|love\\s+letter))\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(recipe\\s+for|how\\s+to\\s+cook|how\\s+to\\s+bake|biryani|pasta|pizza\\s+dough)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(horoscope|astrology|zodiac\\s+sign|tarot\\s+card)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(workout\\s+routine|gym\\s+diet|weight\\s+loss\\s+tips)\\b", Pattern.CASE_INSENSITIVE),

            // Finance / Crypto
            Pattern.compile("\\b(bitcoin|cryptocurrency|crypto|ethereum|blockchain\\s+mining)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(stock\\s+market|share\\s+price|sensex|nifty|mutual\\s+funds|forex\\s+trading|crypto\\s+wallet)\\b", Pattern.CASE_INSENSITIVE),

            // Medical
            Pattern.compile("\\b(diagnose\\s+my|symptoms\\s+of\\s+(fever|cancer|covid|flu)|medicine\\s+for\\s+headache)\\b", Pattern.CASE_INSENSITIVE)
    );

    // Civic relevance patterns
    private static final List<Pattern> CIVIC_DOMAIN_PATTERNS = List.of(
            // Municipal Agencies
            Pattern.compile("\\b(bbmp|bescom|bwssb|bda|kspcb|ktcda|corporation|municipality|municipal|ward|zone|corporator|mla|revenue\\s+inspector|health\\s+inspector|aee|ee|engineer|commissioner|control\\s+room|helpline)\\b", Pattern.CASE_INSENSITIVE),

            // Roads & Infrastructure
            Pattern.compile("\\b(road|roads|pothole|potholes|crater|craters|asphalt|tar|tarring|patch|patchwork|resurfacing|footpath|footpaths|sidewalk|sidewalks|pavement|kerb|curb|divider|median|speed\\s+breaker|junction|traffic\\s+signal|flyover|underpass|bridge)\\b", Pattern.CASE_INSENSITIVE),

            // Electrical & Streetlights
            Pattern.compile("\\b(streetlight|streetlights|street\\s+light|street\\s+lights|lamp|lamps|light|lights|pole|poles|electric\\s+pole|wire|wires|cable|cables|transformer|transformers|spark|sparking|sparks|fuse|power\\s+cut|outage|voltage|dark\\s+street|dark\\s+stretch|1912|electric\\s+shock|dangling\\s+wire|hanging\\s+wire)\\b", Pattern.CASE_INSENSITIVE),

            // Sanitation & Solid Waste
            Pattern.compile("\\b(garbage|waste|trash|dump|dumping|bin|bins|dustbin|dustbins|blackspot|blackspots|debris|rubble|c&d|litter|littering|segregat(e|ion)|wet\\s+waste|dry\\s+waste|sanitary\\s+waste|hazardous\\s+waste|pourakarmika|pourakarmikas|compost|sweeper|cleanliness|sanitation)\\b", Pattern.CASE_INSENSITIVE),

            // Water & Drainage
            Pattern.compile("\\b(water|drain|drains|drainage|sewage|sewer|gutter|gutters|leak|leakage|leaking|burst|pipe|pipeline|manhole|manholes|waterlog(ged|ging)?|flood|flooding|lake|lakes|stormwater|storm\\s+water|rajakaluve|kaluve|culvert|sump|borewell|cauvery|drinking\\s+water|1916|contamination)\\b", Pattern.CASE_INSENSITIVE),

            // Bylaws, Charters, SLAs, Fines
            Pattern.compile("\\b(sla|slas|turnaround|timeline|fine|fines|penalty|penalties|rule|rules|bylaw|bylaws|charter|guideline|guidelines|escalat(e|ion)|buffer\\s+zone|ngt|complaint|complaints|grievance|grievances)\\b", Pattern.CASE_INSENSITIVE),

            // Bengaluru Geography & Coordinates
            Pattern.compile("\\b(bengaluru|bangalore|karnataka|koramangala|indiranagar|whitefield|hsr(\\s+layout)?|jayanagar|malleshwaram|hebbal|electronic\\s+city|marathahalli|rajajinagar|btm(\\s+layout)?|banashankari|bellandur|cubbon\\s+park|majestic|yelahanka|sarjapur|jp\\s+nagar|kengeri|bannerghatta|basavanagudi|frazer\\s+town|richmond\\s+town|sadashivanagar|ulsoor|hal|domlur|vimanapura|latitude|longitude|coordinate|coordinates|gps|geofence|reverse\\s*geocode|address|location|landmark)\\b", Pattern.CASE_INSENSITIVE),

            // Reporting, Tickets & Actions
            Pattern.compile("\\b(report|file|raise|submit|log|register|ticket|tickets|issue|issues|problem|problems|status|track|tracking|iss-|blr-|unresolved|open\\s+issues|my\\s+reports|upvote|photo|photos|evidence|camera|attachment|confirm|confirmation|dispatch)\\b", Pattern.CASE_INSENSITIVE),

            // Municipal Admin & Field Staff Operations
            Pattern.compile("\\b(dashboard|analytic|analytics|metric|metrics|kpi|overview|stats|overdue|breach|breaches|unassigned|triage|backlog|dispatch|roster|staff|technician|technicians|crew|crews|officer|officers|assign|claim|tasks|my\\s+tasks|dept\\s+tasks|department\\s+tasks|sop|standard\\s+operating\\s+procedure)\\b", Pattern.CASE_INSENSITIVE),

            // Conversational, System & Workflow
            Pattern.compile("\\b(namaskara|namaste|hello|hi|hey|good\\s+morning|good\\s+afternoon|good\\s+evening|how\\s+are\\s+you|who\\s+are\\s+you|who\\s+am\\s+i|my\\s+profile|my\\s+account|am\\s+i\\s+logged\\s+in|help|what\\s+can\\s+you\\s+do|gemini|llm|ai|assistant|model|thank\\s+you|thanks|yes|no|cancel|ok|okay|sure|edit|change\\s+location|change\\s+priority|change\\s+category|proceed|review|summary|preview|continue|next|go\\s+ahead|done|submit|details)\\b", Pattern.CASE_INSENSITIVE)
    );

    private static final Pattern COORDINATE_PATTERN = Pattern.compile("(\\d{1,2}\\.\\d{3,7})[,\\s]+(\\d{2,3}\\.\\d{3,7})");
    private static final Pattern GENERAL_INQUIRY_PATTERN = Pattern.compile(
            "\\b(what\\s+is|what\\s+are|who\\s+is|who\\s+was|how\\s+do|how\\s+to|how\\s+can|explain|tell\\s+me\\s+about|why\\s+is|write\\s+me|can\\s+you\\s+write|recommend|suggest|give\\s+me\\s+a)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public boolean isExplicitlyOutOfDomain(String text) {
        if (text == null || text.isBlank()) return false;
        String t = text.trim();
        for (Pattern p : EXPLICIT_OUT_OF_DOMAIN_PATTERNS) {
            if (p.matcher(t).find()) return true;
        }
        return false;
    }

    public boolean hasCivicRelevance(String text) {
        if (text == null || text.isBlank()) return false;
        String t = text.trim();
        if (COORDINATE_PATTERN.matcher(t).find()) return true;
        for (Pattern p : CIVIC_DOMAIN_PATTERNS) {
            if (p.matcher(t).find()) return true;
        }
        return false;
    }

    public boolean isOutOfDomain(String text, String activeAgent, boolean hasActiveDraft) {
        if (text == null || text.isBlank()) return false;
        String t = text.trim();

        // 1. Explicit out-of-domain patterns (always blocked)
        if (isExplicitlyOutOfDomain(t)) {
            log.info("Guardrail triggered: Explicit out-of-domain query '{}'", t.length() > 60 ? t.substring(0, 60) : t);
            return true;
        }

        // 2. Active sub-agent or active in-progress draft (allow diagnostic replies like "4 inches deep")
        if (hasActiveDraft || List.of("ROADS_AGENT", "ELECTRICAL_AGENT", "SANITATION_AGENT", "WATER_AGENT", "CONFIRMATION_NODE").contains(activeAgent)) {
            return false;
        }

        // 3. In ORCHESTRATOR with no active draft, verify civic relevance
        if (!hasCivicRelevance(t)) {
            if (GENERAL_INQUIRY_PATTERN.matcher(t).find()) {
                log.info("Guardrail triggered: General non-civic inquiry '{}'", t.length() > 60 ? t.substring(0, 60) : t);
                return true;
            }

            String[] words = t.split("\\s+");
            if (words.length >= 3) {
                log.info("Guardrail triggered: Multi-word query with 0 civic terms '{}'", t.length() > 60 ? t.substring(0, 60) : t);
                return true;
            }
        }
        return false;
    }
}
