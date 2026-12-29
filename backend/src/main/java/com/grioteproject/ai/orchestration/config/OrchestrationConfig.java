package com.grioteproject.ai.orchestration.config;

import com.grioteproject.ai.intelligence.context.ContextAssembler;
import com.grioteproject.ai.intelligence.intent.IntentClassifier;
import com.grioteproject.ai.intelligence.llm.LlmGateway;
import com.grioteproject.ai.intelligence.prompt.PromptComposer;
import com.grioteproject.ai.intelligence.prompt.PromptRepository;
import com.grioteproject.ai.intelligence.retrieval.KnowledgeRetriever;
import com.grioteproject.ai.intelligence.validation.ResponseValidator;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.orchestration.PipelineTelemetry;
import com.grioteproject.ai.orchestration.application.PipelineOrchestrator;
import com.grioteproject.ai.orchestration.domain.InputGuard;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.HexFormat;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(OrchestrationProperties.class)
class OrchestrationConfig {

    @Bean
    AiOrchestrator aiOrchestrator(OrchestrationProperties properties, IntentClassifier intents, ContextAssembler contexts,
                                  KnowledgeRetriever retriever, PromptRepository prompts, PromptComposer composer,
                                  LlmGateway llm, ResponseValidator validator, ObjectProvider<PipelineTelemetry> telemetry,
                                  Clock clock) {
        SecureRandom random = new SecureRandom();
        return new PipelineOrchestrator(new InputGuard(properties.maxQuestionChars()), intents, contexts, retriever, prompts,
                composer, llm, validator, properties.budget(), telemetry.getIfAvailable(() -> PipelineTelemetry.NONE), clock,
                () -> "GRIOTE-" + HexFormat.of().formatHex(bytes(random)));
    }

    // A fresh canary per answer: a leaked one says nothing about the next prompt.
    private static byte[] bytes(SecureRandom random) {
        byte[] bytes = new byte[8];
        random.nextBytes(bytes);
        return bytes;
    }
}
