package com.cityreporter.ai.rag;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

/**
 * Civic RAG Service powered by Spring AI Framework.
 * Uses Spring AI VectorStore and Document abstractions for municipal knowledge retrieval.
 */
@Service
public class CivicRagService {

    private static final Logger log = LoggerFactory.getLogger(CivicRagService.class);

    private static final Set<String> QUERY_STOPWORDS = Set.of(
            "the", "and", "for", "are", "what", "when", "where", "which", "who", "how",
            "with", "from", "this", "that", "your", "you", "official", "bengaluru", "under"
    );

    private final SpringAiOpenAiEmbeddingModel embeddingModel;
    private final List<Document> loadedDocuments = new CopyOnWriteArrayList<>();
    private SimpleVectorStore vectorStore;

    @Value("${civic.rag.cache-file:data/openai_civic_vectors.json}")
    private String cacheFilePath = "data/openai_civic_vectors.json";

    private static final List<Pattern> CIVIC_KNOWLEDGE_PATTERNS = List.of(
            Pattern.compile("\\bsla\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\btimeline\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bturnaround\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhow\\s+long\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhow\\s+many\\s+(hours|days)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bdeadline\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bfine\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bfines\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bpenalty\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bpenalties\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\brule\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\brules\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bbylaw\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bbylaws\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bguideline\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bguidelines\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcharter\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcitizen\\s+charter\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsegregat(e|ion)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bwet\\s+waste\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bdry\\s+waste\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bsanitary\\s+waste\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhazardous\\s+waste\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bbuffer\\s+zone\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\blake\\s+buffer\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bngt\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhelpline\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcontrol\\s+room\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bescalat(e|ion)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcontact\\s+(number|details)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bphone\\s+number\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b1912\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b1916\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\brajakaluve\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bc&d\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bdebris\\s+(dumping|disposal|plant)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bwho\\s+is\\s+responsible\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bwhich\\s+department\\b", Pattern.CASE_INSENSITIVE)
    );

    public CivicRagService(SpringAiOpenAiEmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    @PostConstruct
    public void init() {
        this.vectorStore = SimpleVectorStore.builder(embeddingModel).build();
        List<Document> parsedDocs = loadKnowledgeDocuments();
        loadedDocuments.clear();
        loadedDocuments.addAll(parsedDocs);

        File cacheFile = resolveCacheFile();
        if (cacheFile.exists()) {
            try {
                vectorStore.load(cacheFile);
                log.info("Spring AI SimpleVectorStore successfully loaded from disk cache: {}", cacheFile.getPath());
                return;
            } catch (Exception e) {
                log.warn("Failed to load Spring AI vector cache ({}); re-indexing...", e.getMessage());
            }
        }

        log.info("Indexing municipal knowledge documents into Spring AI VectorStore from classpath:knowledge/*.md...");
        ingestKnowledgeBase();
    }

    private File resolveCacheFile() {
        File direct = new File(cacheFilePath);
        if (direct.exists()) {
            return direct;
        }
        File modulePrefixed = new File("cityreporter-ai-service", cacheFilePath);
        if (modulePrefixed.exists()) {
            return modulePrefixed;
        }
        File moduleDir = new File("cityreporter-ai-service");
        return moduleDir.isDirectory() ? modulePrefixed : direct;
    }

    private List<Document> loadKnowledgeDocuments() {
        List<Document> allDocs = new ArrayList<>();
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath*:knowledge/*.md");
            for (Resource res : resources) {
                String filename = res.getFilename() != null ? res.getFilename() : "document.md";
                try (InputStream is = res.getInputStream()) {
                    String fullText = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                    allDocs.addAll(chunkDocument(filename, fullText));
                }
            }
        } catch (Exception e) {
            log.warn("Failed to read municipal knowledge markdown documents: {}", e.getMessage());
        }
        return allDocs;
    }

    public synchronized void ingestKnowledgeBase() {
        try {
            List<Document> allDocs = loadKnowledgeDocuments();
            if (allDocs.isEmpty()) {
                log.warn("No municipal markdown documents found in classpath:knowledge/*.md");
                return;
            }

            loadedDocuments.clear();
            loadedDocuments.addAll(allDocs);

            embeddingModel.resetFallbackTracker();
            vectorStore.add(allDocs);
            if (embeddingModel.isLiveConfigured() && !embeddingModel.hadRecentFallback()) {
                try {
                    File file = resolveCacheFile();
                    if (file.getParentFile() != null) file.getParentFile().mkdirs();
                    vectorStore.save(file);
                    log.info("Successfully ingested {} chunks into Spring AI VectorStore and saved to cache '{}'",
                            allDocs.size(), file.getPath());
                } catch (Exception ex) {
                    log.warn("Could not save Spring AI vector store to disk: {}", ex.getMessage());
                }
            } else {
                log.info("Skipping vector cache write to '{}' (live OpenAI embeddings unavailable or fell back).", cacheFilePath);
            }
        } catch (Exception e) {
            log.error("Failed to ingest knowledge base into Spring AI VectorStore: {}", e.getMessage(), e);
        }
    }

    private List<Document> chunkDocument(String filename, String content) {
        String title = extractTitle(content, filename);
        String department = detectDepartment(filename, content);
        String category = detectCategory(filename);

        List<Document> documents = new ArrayList<>();
        String[] sections = content.split("(?=\\n## )");
        int chunkIdx = 1;

        for (String section : sections) {
            String trimmed = section.trim();
            if (trimmed.isEmpty() || trimmed.equals("# " + title)) {
                continue;
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("title", title);
            metadata.put("department", department);
            metadata.put("source", filename);
            metadata.put("category", category);
            metadata.put("chunk_index", chunkIdx++);

            if (trimmed.length() <= 850) {
                documents.add(new Document(trimmed, metadata));
            } else {
                int start = 0;
                while (start < trimmed.length()) {
                    int end = Math.min(start + 700, trimmed.length());
                    String part = trimmed.substring(start, end).trim();
                    if (!part.isEmpty()) {
                        documents.add(new Document(part, new HashMap<>(metadata)));
                    }
                    if (end >= trimmed.length()) break;
                    start += 600;
                }
            }
        }

        return documents;
    }

    private String extractTitle(String content, String fallbackFilename) {
        for (String line : content.split("\n")) {
            line = line.trim();
            if (line.startsWith("# ")) {
                return line.substring(2).trim();
            }
        }
        return fallbackFilename.replace(".md", "").replace("_", " ").toUpperCase();
    }

    private String detectDepartment(String filename, String content) {
        String lower = (filename + " " + content).toLowerCase();
        if (lower.contains("bescom")) return "BESCOM";
        if (lower.contains("bwssb")) return "BWSSB";
        if (lower.contains("solid waste") || lower.contains("sanitation")) return "BBMP Sanitation";
        if (lower.contains("lake") || lower.contains("buffer") || lower.contains("ngt")) return "KTCDA / Lake Authority";
        return "BBMP Public Works";
    }

    private String detectCategory(String filename) {
        String fn = filename.toLowerCase();
        if (fn.contains("street") || fn.contains("bescom")) return "ELECTRICAL";
        if (fn.contains("water") || fn.contains("drain") || fn.contains("bwssb")) return "WATER";
        if (fn.contains("waste") || fn.contains("sanitation")) return "SANITATION";
        if (fn.contains("lake")) return "LAKES";
        return "ROADS";
    }

    /**
     * Search municipal documents using Spring AI's similaritySearch when live embeddings
     * succeed, and fall back to lexical + multi-source ranking when running in mock/offline
     * mode so hash vectors are never compared against precomputed semantic vectors.
     */
    public List<Document> retrieveCivicKnowledge(String query, int topK) {
        if (query == null || query.isBlank() || topK <= 0) return Collections.emptyList();

        if (embeddingModel.isLiveConfigured() && vectorStore != null) {
            try {
                embeddingModel.resetFallbackTracker();
                List<Document> semanticResults = vectorStore.similaritySearch(
                        SearchRequest.builder().query(query).topK(topK).build()
                );
                if (!embeddingModel.hadRecentFallback() && !semanticResults.isEmpty()) {
                    if (!isBroadPolicyQuery(query)) {
                        return semanticResults;
                    }
                    return diversifyBySource(semanticResults, lexicalSearch(query, topK), topK);
                }
            } catch (Exception e) {
                log.warn("Spring AI similarity search failed: {}", e.getMessage());
            }
        }

        if (!loadedDocuments.isEmpty()) {
            return lexicalSearch(query, topK);
        }
        return Collections.emptyList();
    }

    private boolean isBroadPolicyQuery(String query) {
        String lower = query.toLowerCase();
        boolean hasPolicyTerms = lower.contains("sla") || lower.contains("bylaw") || lower.contains("penalt") || lower.contains("charter");
        boolean namesSpecificAgency = lower.contains("pothole") || lower.contains("bescom") || lower.contains("bwssb") || lower.contains("lake");
        return hasPolicyTerms && !namesSpecificAgency;
    }

    private List<Document> diversifyBySource(List<Document> primary, List<Document> secondary, int topK) {
        List<Document> merged = new ArrayList<>();
        Set<String> seenSources = new LinkedHashSet<>();

        for (Document d : primary) {
            String src = String.valueOf(d.getMetadata().getOrDefault("source", ""));
            if (seenSources.add(src) && merged.size() < topK) {
                merged.add(d);
            }
        }
        for (Document d : secondary) {
            String src = String.valueOf(d.getMetadata().getOrDefault("source", ""));
            if (seenSources.add(src) && merged.size() < topK) {
                merged.add(d);
            }
        }
        for (Document d : primary) {
            if (merged.size() >= topK) break;
            if (!merged.contains(d)) merged.add(d);
        }
        return merged;
    }

    private List<Document> lexicalSearch(String query, int topK) {
        Set<String> terms = new LinkedHashSet<>(tokenizeAndNormalize(query));
        if (terms.isEmpty()) {
            return loadedDocuments.stream().limit(topK).toList();
        }

        record ScoredDoc(Document doc, double score) {}
        List<ScoredDoc> scored = new ArrayList<>();

        for (Document doc : loadedDocuments) {
            String title = String.valueOf(doc.getMetadata().getOrDefault("title", ""));
            String department = String.valueOf(doc.getMetadata().getOrDefault("department", ""));
            String category = String.valueOf(doc.getMetadata().getOrDefault("category", ""));
            Set<String> headerTerms = new HashSet<>(tokenizeAndNormalize(title + " " + department + " " + category));
            Set<String> bodyTerms = new HashSet<>(tokenizeAndNormalize(doc.getText() != null ? doc.getText() : ""));

            double score = 0.0;
            for (String term : terms) {
                if (headerTerms.contains(term)) {
                    score += 3.5;
                }
                if (bodyTerms.contains(term)) {
                    score += 2.0;
                }
            }
            if (score > 0.0) {
                scored.add(new ScoredDoc(doc, score));
            }
        }

        scored.sort((a, b) -> Double.compare(b.score(), a.score()));

        if (scored.isEmpty()) {
            return loadedDocuments.stream().limit(topK).toList();
        }

        // First pick top-scoring chunk per distinct source document for broad queries,
        // then fill remaining slots with highest overall scores
        List<Document> results = new ArrayList<>();
        Set<String> pickedSources = new HashSet<>();

        if (isBroadPolicyQuery(query)) {
            for (ScoredDoc sd : scored) {
                String src = String.valueOf(sd.doc().getMetadata().getOrDefault("source", ""));
                if (pickedSources.add(src)) {
                    results.add(sd.doc());
                    if (results.size() >= topK) return results;
                }
            }
        }

        for (ScoredDoc sd : scored) {
            if (results.size() >= topK) break;
            if (!results.contains(sd.doc())) {
                results.add(sd.doc());
            }
        }
        return results;
    }

    private List<String> tokenizeAndNormalize(String text) {
        String[] rawTokens = text.toLowerCase().split("[^a-z0-9]+");
        List<String> normalized = new ArrayList<>();
        for (String token : rawTokens) {
            if (token.length() < 2 || QUERY_STOPWORDS.contains(token)) continue;
            if (token.endsWith("ies") && token.length() > 4) {
                token = token.substring(0, token.length() - 3) + "y";
            } else if (token.endsWith("s") && token.length() > 3 && !token.endsWith("ss")) {
                token = token.substring(0, token.length() - 1);
            }
            normalized.add(token);
        }
        return normalized;
    }

    public String formatRagContextForPrompt(List<Document> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("OFFICIAL BENGALURU MUNICIPAL POLICY & CITIZEN CHARTER REFERENCES:\n");
        for (int i = 0; i < chunks.size(); i++) {
            Document c = chunks.get(i);
            String title = (String) c.getMetadata().getOrDefault("title", "Municipal Charter");
            String department = (String) c.getMetadata().getOrDefault("department", "BBMP");
            String source = (String) c.getMetadata().getOrDefault("source", "Policy Document");

            sb.append(String.format("--- [Reference %d: %s (%s) | Source: %s] ---\n",
                    i + 1, title, department, source));
            sb.append(c.getText().trim()).append("\n\n");
        }
        sb.append("(Instruction: Use the above verified references to accurately state SLAs, fines, contact numbers, or rules. Cite the official source in your answer.)");
        return sb.toString();
    }

    public boolean isCivicKnowledgeQuery(String text) {
        if (text == null || text.isBlank()) return false;
        String t = text.trim();
        for (Pattern p : CIVIC_KNOWLEDGE_PATTERNS) {
            if (p.matcher(t).find()) {
                return true;
            }
        }
        return false;
    }

    public VectorStore getVectorStore() {
        return vectorStore;
    }
}
