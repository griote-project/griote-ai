package com.grioteproject.ai.intelligence.config;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.intelligence.context.ContextAssembler;
import com.grioteproject.ai.intelligence.context.adapter.SlidingWindowContextAssembler;
import com.grioteproject.ai.intelligence.intent.IntentClassifier;
import com.grioteproject.ai.intelligence.intent.adapter.KeywordIntentClassifier;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.adapter.LlmProperties;
import com.grioteproject.ai.intelligence.llm.adapter.OfflineLlmGateway;
import com.grioteproject.ai.intelligence.llm.adapter.OpenAiCompatibleLlmGateway;
import com.grioteproject.ai.intelligence.prompt.PromptComposer;
import com.grioteproject.ai.intelligence.prompt.PromptRepository;
import com.grioteproject.ai.intelligence.prompt.adapter.PromptProperties;
import com.grioteproject.ai.intelligence.prompt.adapter.ResourcePromptRepository;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.retrieval.adapter.CorpusRetriever;
import com.grioteproject.ai.intelligence.validation.ResponseValidator;
import com.grioteproject.ai.intelligence.validation.adapter.RuleBasedResponseValidator;
import com.grioteproject.ai.knowledge.KnowledgeSearch;
import java.net.http.HttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;
import tools.jackson.databind.ObjectMapper;

/** The one place that chooses an implementation for each of the six ports. */
@Configuration
@EnableConfigurationProperties({LlmProperties.class, PromptProperties.class})
class IntelligenceConfig {

    @Bean
    IntentClassifier intentClassifier() {
        return new KeywordIntentClassifier();
    }

    @Bean
    ContextAssembler contextAssembler() {
        return new SlidingWindowContextAssembler();
    }

    @Bean
    KnowledgeRetriever knowledgeRetriever(KnowledgeSearch search, ScientificSourceConnector sources) {
        return new CorpusRetriever(search, sources);
    }

    @Bean
    PromptRepository promptRepository(ResourceLoader resources, PromptProperties properties) {
        return new ResourcePromptRepository(resources, properties);
    }

    @Bean
    PromptComposer promptComposer() {
        return new PromptComposer();
    }

    @Bean
    LlmGateway llmGateway(LlmProperties properties, ObjectMapper json) {
        return switch (properties.provider()) {
            case OFFLINE -> new OfflineLlmGateway();
            case OPENAI_COMPATIBLE -> new OpenAiCompatibleLlmGateway(
                    HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build(), json, properties);
        };
    }

    @Bean
    ResponseValidator responseValidator() {
        return RuleBasedResponseValidator.standard();
    }
}
