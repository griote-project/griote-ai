package com.grioteproject.ai.knowledge.config;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.knowledge.CorpusSynchronizer;
import com.grioteproject.ai.knowledge.KnowledgeSearch;
import com.grioteproject.ai.knowledge.adapter.EmbeddingProperties;
import com.grioteproject.ai.knowledge.adapter.NoEmbeddingModel;
import com.grioteproject.ai.knowledge.adapter.OpenAiCompatibleEmbeddingModel;
import com.grioteproject.ai.knowledge.application.HybridSearch;
import com.grioteproject.ai.knowledge.application.IngestionService;
import com.grioteproject.ai.knowledge.domain.Chunker;
import com.grioteproject.ai.knowledge.domain.ReciprocalRankFusion;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.IndexReader;
import com.grioteproject.ai.knowledge.port.IndexWriter;
import com.grioteproject.ai.knowledge.port.IngestionJournal;
import java.net.http.HttpClient;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties({KnowledgeProperties.class, EmbeddingProperties.class})
class KnowledgeConfig {

    @Bean
    EmbeddingModel embeddingModel(EmbeddingProperties properties, ObjectMapper json) {
        return switch (properties.provider()) {
            case NONE -> new NoEmbeddingModel();
            case OPENAI_COMPATIBLE -> new OpenAiCompatibleEmbeddingModel(
                    HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build(), json, properties, IndexWriter.VECTOR_DIMENSIONS);
        };
    }

    @Bean
    CorpusSynchronizer corpusSynchronizer(ScientificSourceConnector source, IndexWriter index, IngestionJournal journal,
                                          EmbeddingModel embeddings, KnowledgeProperties properties, EmbeddingProperties embedding, Clock clock) {
        KnowledgeProperties.Chunking chunking = properties.chunking();
        return new IngestionService(source, index, journal, embeddings,
                new Chunker(chunking.targetTokens(), chunking.maxTokens(), chunking.overlapTokens()), embedding.batchSize(), clock);
    }

    @Bean
    KnowledgeSearch knowledgeSearch(IndexReader index, EmbeddingModel embeddings, KnowledgeProperties properties) {
        KnowledgeProperties.Search search = properties.search();
        return new HybridSearch(index, embeddings, new ReciprocalRankFusion(ReciprocalRankFusion.PAPER_K),
                search.candidates(), search.minSimilarity(), search.maxPerWork());
    }
}
