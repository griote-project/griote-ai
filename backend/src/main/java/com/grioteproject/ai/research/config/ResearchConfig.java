package com.grioteproject.ai.research.config;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.research.QuestionQuota;
import com.grioteproject.ai.research.ResearchAssistant;
import com.grioteproject.ai.research.application.DefaultResearchAssistant;
import com.grioteproject.ai.research.port.AnswerTraceLog;
import com.grioteproject.ai.research.port.QuestionLedger;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ResearchProperties.class)
class ResearchConfig {

    @Bean
    QuestionQuota questionQuota(ResearchProperties properties) {
        return new QuestionQuota(properties.quota().maxQuestions(), properties.quota().window());
    }

    @Bean
    ResearchAssistant researchAssistant(ConversationService conversations, AiOrchestrator orchestrator, AnswerTraceLog traces,
                                        QuestionLedger ledger, QuestionQuota quota, Clock clock) {
        return new DefaultResearchAssistant(conversations, orchestrator, traces, ledger, quota, clock);
    }
}
