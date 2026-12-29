package com.grioteproject.ai.research.config;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.orchestration.AiOrchestrator;
import com.grioteproject.ai.research.ResearchAssistant;
import com.grioteproject.ai.research.application.DefaultResearchAssistant;
import com.grioteproject.ai.research.port.AnswerTraceLog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ResearchConfig {

    @Bean
    ResearchAssistant researchAssistant(ConversationService conversations, AiOrchestrator orchestrator, AnswerTraceLog traces) {
        return new DefaultResearchAssistant(conversations, orchestrator, traces);
    }
}
