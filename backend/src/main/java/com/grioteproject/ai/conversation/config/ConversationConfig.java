package com.grioteproject.ai.conversation.config;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.conversation.application.DefaultConversationService;
import com.grioteproject.ai.conversation.port.ConversationStore;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConversationConfig {

    @Bean
    ConversationService conversationService(ConversationStore store, Clock clock) {
        return new DefaultConversationService(store, clock);
    }
}
