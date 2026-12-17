# Package `com.cityreporter.ai.rag`

## Overview
The `com.cityreporter.ai.rag` package implements the Retrieval-Augmented Generation (RAG) architecture for municipal knowledge retrieval. It leverages **Spring AI's** `VectorStore`, `Document`, and `EmbeddingModel` abstractions to index official BBMP, BESCOM, and BWSSB policy documents, chunk them into semantic sections, embed them into high-dimensional vector representations, and perform cosine similarity search to ground conversational replies.

---

## Classes in this Package

| Class Name | Type | Core Responsibility |
| :--- | :--- | :--- |
| [`CivicRagService`](./CivicRagService.md) | `@Service` Knowledge Service | Manages Spring AI's `SimpleVectorStore`, document chunking, metadata extraction (department, title, source), disk cache persistence, and knowledge prompt assembly. |
| [`SpringAiGeminiEmbeddingModel`](./SpringAiGeminiEmbeddingModel.md) | `@Component` `EmbeddingModel` | Implements the official Spring AI `EmbeddingModel` interface, delegating vector generation to `GeminiApiClient`. |

---

## RAG Knowledge Ingestion & Retrieval Pipeline
```mermaid
flowchart TD
    subgraph Ingestion Pipeline
        MD[Markdown Documents in classpath:knowledge/*.md] --> Reader[ResourcePatternResolver]
        Reader --> Chunker[Semantic Chunking by ## Headings]
        Chunker --> Metadata[Extract Title, Dept, Category & Chunk Index]
        Metadata --> Embedder[SpringAiGeminiEmbeddingModel]
        Embedder --> Store[SimpleVectorStore]
        Store --> DiskCache[(data/spring_ai_civic_vectors.json)]
    end

    subgraph Retrieval Pipeline
        UserQuery[Citizen Policy / SLA Inquiry] --> VectorSearch[vectorStore.similaritySearch]
        DiskCache -.->|Fast Startup Loading| Store
        Store --> VectorSearch
        VectorSearch --> TopK[Top K Documents]
        TopK --> ContextFormatter[formatRagContextForPrompt]
        ContextFormatter --> GeminiPrompt[Grounded Gemini Generation]
    end
```
