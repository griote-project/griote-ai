package com.grioteproject.ai.intelligence.config;

import com.grioteproject.ai.integration.ScientificSourceConnector;
import com.grioteproject.ai.intelligence.context.ContextAssembler;
import com.grioteproject.ai.intelligence.context.adapter.SlidingWindowContextAssembler;
import com.grioteproject.ai.intelligence.intent.IntentClassifier;
import com.grioteproject.ai.intelligence.intent.adapter.CascadingIntentClassifier;
import com.grioteproject.ai.intelligence.intent.adapter.KeywordIntentClassifier;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.llm.adapter.LlmProperties;
import com.grioteproject.ai.intelligence.llm.adapter.OfflineLlmGateway;
import com.grioteproject.ai.intelligence.llm.adapter.SpringAiLlmGateway;
import com.grioteproject.ai.intelligence.prompt.PromptComposer;
import com.grioteproject.ai.intelligence.prompt.PromptRepository;
import com.grioteproject.ai.intelligence.prompt.adapter.PromptProperties;
import com.grioteproject.ai.intelligence.prompt.adapter.ResourcePromptRepository;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.retrieval.adapter.CorpusRetriever;
import com.grioteproject.ai.intelligence.validation.ResponseValidator;
import com.grioteproject.ai.intelligence.validation.adapter.RuleBasedResponseValidator;
import com.grioteproject.ai.knowledge.KnowledgeSearch;
import io.micrometer.observation.ObservationRegistry;
import java.time.Duration;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ResourceLoader;

/** The one place that chooses an implementation for each of the six ports. */
@Configuration
@EnableConfigurationProperties({LlmProperties.class, PromptProperties.class})
class IntelligenceConfig {

    /** Between two chunks of a streamed answer: past it, the provider is considered stalled. */
    private static final Duration IDLE_TIMEOUT = Duration.ofSeconds(45);

    /** keywords: rules only. cascade: the model settles the questions the rules are unsure of. */
    @Bean
    IntentClassifier intentClassifier(LlmGateway llm, LlmProperties properties,
                                      @org.springframework.beans.factory.annotation.Value("${griote.intent.router:keywords}") String router) {
        KeywordIntentClassifier keywords = new KeywordIntentClassifier();
        boolean cascade = "cascade".equals(router) && properties.provider() != LlmProperties.Provider.OFFLINE;
        return cascade ? new CascadingIntentClassifier(keywords, llm) : keywords;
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

    /** Spring AI's chat model, with its gen_ai observations on the application's registry. */
    @Bean
    LlmGateway llmGateway(LlmProperties properties, ObjectProvider<ObservationRegistry> observations) {
        return switch (properties.provider()) {
            case OFFLINE -> new OfflineLlmGateway();
            case OPENAI_COMPATIBLE -> {
                properties.requireComplete();
                OpenAiChatModel chat = OpenAiChatModel.builder()
                        .options(SpringAiLlmGateway.defaults(properties))
                        .observationRegistry(observations.getIfAvailable(() -> ObservationRegistry.NOOP))
                        .build();
                yield new SpringAiLlmGateway(chat, properties, IDLE_TIMEOUT);
            }
        };
    }

    @Bean
    ResponseValidator responseValidator() {
        return RuleBasedResponseValidator.standard();
    }
}
