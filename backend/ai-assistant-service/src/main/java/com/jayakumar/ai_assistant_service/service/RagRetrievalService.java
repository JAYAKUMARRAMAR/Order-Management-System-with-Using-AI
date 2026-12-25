package com.jayakumar.ai_assistant_service.service;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.jayakumar.ai_assistant_service.config.QdrantProperties;
import com.jayakumar.ai_assistant_service.config.RagProperties;
import com.jayakumar.ai_assistant_service.dto.QdrantSearchResult;
import com.jayakumar.ai_assistant_service.dto.RetrievedChunk;
import com.jayakumar.ai_assistant_service.exception.OllamaClientException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class RagRetrievalService {
    private static final Logger log = LoggerFactory.getLogger(RagRetrievalService.class);
    public enum RetrievalMode {
        CURRENT_ONLY,
        DIAGNOSTIC_CONFLICT
    }

    private final EmbeddingService embeddingService;
    private final QdrantVectorStore qdrantVectorStore;
    private final QdrantProperties qdrantProperties;
    private final RagProperties ragProperties;

    public RagRetrievalService(
            EmbeddingService embeddingService,
            QdrantVectorStore qdrantVectorStore,
            QdrantProperties qdrantProperties,
            RagProperties ragProperties) {
        this.embeddingService = embeddingService;
        this.qdrantVectorStore = qdrantVectorStore;
        this.qdrantProperties = qdrantProperties;
        this.ragProperties = ragProperties;
    }

    public List<RetrievedChunk> retrieve(String input, long customerId) {
        return retrieve(input, customerId, RetrievalMode.CURRENT_ONLY);
    }

    public List<RetrievedChunk> retrieve(
            String input,
            long customerId,
            RetrievalMode retrievalMode) {
        if (!StringUtils.hasText(input)) {
            throw new IllegalArgumentException("Retrieval input is required");
        }
        if (customerId <= 0) {
            throw new IllegalArgumentException("A positive customer ID is required");
        }
        if (retrievalMode == null) {
            throw new IllegalArgumentException("Retrieval mode is required");
        }

        long totalStarted = System.nanoTime();

        long stageStarted = System.nanoTime();
        qdrantVectorStore.ensureCollection();
        log.info("RAG stage=QdrantEnsureCollection elapsedMs={}", (System.nanoTime() - stageStarted) / 1_000_000);
        stageStarted = System.nanoTime();
        List<List<Double>> embeddings = embeddingService.embed(List.of(input));
        log.info("RAG stage=Embedding elapsedMs={}", (System.nanoTime() - stageStarted) / 1_000_000);
        if (embeddings == null
                || embeddings.size() != 1
                || !isValidVector(embeddings.get(0))) {
            throw new OllamaClientException("Ollama returned an invalid embedding response");
        }

        stageStarted = System.nanoTime();
        List<QdrantSearchResult> matches = qdrantVectorStore.search(
                embeddings.get(0),
                customerId,
                ragProperties.getTopK(),
                retrievalMode == RetrievalMode.CURRENT_ONLY);
        log.info("RAG stage=QdrantSearch elapsedMs={} matches={}", (System.nanoTime() - stageStarted) / 1_000_000, matches.size());
        List<RetrievedChunk> retrievedChunks = new ArrayList<>();
        int contextCharacters = 0;
        for (QdrantSearchResult match : matches) {
            if (match.score() < ragProperties.getMinScore()) {
                continue;
            }
            if (contextCharacters + match.text().length()
                    > ragProperties.getMaxContextCharacters()) {
                break;
            }
            contextCharacters += match.text().length();
            retrievedChunks.add(new RetrievedChunk(
                    "[S" + (retrievedChunks.size() + 1) + "]",
                    match.documentId(),
                    match.fileName(),
                    match.chunkIndex(),
                    match.text(),
                    match.score()));
        }
        log.info("RAG stage=Total elapsedMs={} returnedChunks={} contextCharacters={}", (System.nanoTime() - totalStarted) / 1_000_000, retrievedChunks.size(), contextCharacters);
        return List.copyOf(retrievedChunks);
    }

    private boolean isValidVector(List<Double> vector) {
        return vector != null
                && vector.size() == qdrantProperties.getVectorSize()
                && vector.stream().allMatch(value -> value != null && Double.isFinite(value));
    }
}
