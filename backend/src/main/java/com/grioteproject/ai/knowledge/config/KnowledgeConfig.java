package com.grioteproject.ai.knowledge.config;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.knowledge.CorpusChanges;
import com.grioteproject.ai.knowledge.KnowledgeSearch;
import com.grioteproject.ai.knowledge.adapter.CachedEmbeddingModel;
import com.grioteproject.ai.knowledge.adapter.CompositeTextExtractor;
import com.grioteproject.ai.knowledge.adapter.DirectChangeQueue;
import com.grioteproject.ai.knowledge.adapter.EmbeddingProperties;
import com.grioteproject.ai.knowledge.adapter.IngestionMetrics;
import com.grioteproject.ai.knowledge.adapter.MarkdownTextExtractor;
import com.grioteproject.ai.knowledge.adapter.NoDocumentArchive;
import com.grioteproject.ai.knowledge.adapter.NoEmbeddingModel;
import com.grioteproject.ai.knowledge.adapter.PdfTextExtractor;
import com.grioteproject.ai.knowledge.adapter.S3DocumentArchive;
import com.grioteproject.ai.knowledge.adapter.SpringAiEmbeddingModel;
import com.grioteproject.ai.knowledge.adapter.StorageProperties;
import com.grioteproject.ai.knowledge.adapter.ValkeyChangeQueue;
import com.grioteproject.ai.knowledge.application.HybridSearch;
import com.grioteproject.ai.knowledge.application.IngestionService;
import com.grioteproject.ai.knowledge.application.QueuedCorpusChanges;
import com.grioteproject.ai.knowledge.domain.Chunker;
import com.grioteproject.ai.knowledge.domain.ReciprocalRankFusion;
import com.grioteproject.ai.knowledge.port.ChangeQueue;
import com.grioteproject.ai.knowledge.port.DocumentArchive;
import com.grioteproject.ai.knowledge.port.EmbeddingModel;
import com.grioteproject.ai.knowledge.port.IndexReader;
import com.grioteproject.ai.knowledge.port.IndexWriter;
import com.grioteproject.ai.knowledge.port.IngestionJournal;
import com.grioteproject.ai.knowledge.port.TextExtractor;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * The implementations of the knowledge ports. Valkey ({@code griote.valkey.enabled}) adds the
 * shared ingestion queue and the cache of query vectors; without it each instance applies
 * changes itself and embeds every query.
 */
@Configuration
@EnableConfigurationProperties({KnowledgeProperties.class, EmbeddingProperties.class, StorageProperties.class})
class KnowledgeConfig {

    private static final Duration QUERY_VECTOR_TTL = Duration.ofDays(7);
    private static final Duration CLAIM_ABANDONED_AFTER = Duration.ofMinutes(10);

    private final boolean valkey;
    private final ObjectProvider<StringRedisTemplate> templates;

    KnowledgeConfig(@Value("${griote.valkey.enabled:false}") boolean valkey, ObjectProvider<StringRedisTemplate> templates) {
        this.valkey = valkey;
        this.templates = templates;
    }

    @Bean
    EmbeddingModel embeddingModel(EmbeddingProperties properties, ObjectProvider<ObservationRegistry> observations) {
        EmbeddingModel model = switch (properties.provider()) {
            case NONE -> new NoEmbeddingModel();
            case OPENAI_COMPATIBLE -> new SpringAiEmbeddingModel(OpenAiEmbeddingModel.builder()
                    .options(OpenAiEmbeddingOptions.builder()
                            .baseUrl(properties.baseUrl())
                            .apiKey(properties.apiKey() == null || properties.apiKey().isBlank() ? "none" : properties.apiKey())
                            .model(properties.model())
                            .timeout(properties.requestTimeout())
                            .maxRetries(2)
                            .build())
                    .observationRegistry(observations.getIfAvailable(() -> ObservationRegistry.NOOP))
                    .build(), properties, IndexWriter.VECTOR_DIMENSIONS);
        };
        return valkey && model.configured() ? new CachedEmbeddingModel(model, templates.getObject(), QUERY_VECTOR_TTL) : model;
    }

    @Bean
    TextExtractor textExtractor() {
        return new CompositeTextExtractor(List.of(new MarkdownTextExtractor(), new PdfTextExtractor()));
    }

    @Bean
    DocumentArchive documentArchive(StorageProperties storage) {
        return switch (storage.provider()) {
            case NONE -> new NoDocumentArchive();
            case S3 -> new S3DocumentArchive(S3Client.builder()
                    .endpointOverride(URI.create(storage.endpoint()))
                    .region(Region.of(storage.region()))
                    .forcePathStyle(storage.pathStyle())
                    .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(storage.accessKey(), storage.secretKey())))
                    .httpClient(UrlConnectionHttpClient.create())
                    .build(), storage.bucket());
        };
    }

    @Bean
    IngestionService corpusSynchronizer(ScientificSourceConnector source, IndexWriter index, IngestionJournal journal,
                                        EmbeddingModel embeddings, TextExtractor extractor, DocumentArchive archive,
                                        KnowledgeProperties properties, EmbeddingProperties embedding, Clock clock) {
        KnowledgeProperties.Chunking chunking = properties.chunking();
        return new IngestionService(source, index, journal, embeddings, extractor, archive,
                new Chunker(chunking.targetTokens(), chunking.maxTokens(), chunking.overlapTokens()), embedding.batchSize(),
                properties.ingestion().maxFileBytes(), clock);
    }

    @Bean
    ChangeQueue changeQueue() {
        if (!valkey) {
            return new DirectChangeQueue();
        }
        // One consumer name per process: a restarted replica claims back what it left pending.
        return new ValkeyChangeQueue(templates.getObject(), ManagementFactory.getRuntimeMXBean().getName(), CLAIM_ABANDONED_AFTER);
    }

    @Bean
    CorpusChanges corpusChanges(ChangeQueue queue, IngestionService ingestion, IngestionJournal journal,
                                MeterRegistry registry, Clock clock) {
        IngestionMetrics.register(registry, queue, journal::oldestUnfinished, clock);
        return new QueuedCorpusChanges(queue, ingestion);
    }

    @Bean
    KnowledgeSearch knowledgeSearch(IndexReader index, EmbeddingModel embeddings, KnowledgeProperties properties) {
        KnowledgeProperties.Search search = properties.search();
        return new HybridSearch(index, embeddings, new ReciprocalRankFusion(ReciprocalRankFusion.PAPER_K),
                search.candidates(), search.minSimilarity(), search.confidentSimilarity(), search.maxPerWork());
    }
}
