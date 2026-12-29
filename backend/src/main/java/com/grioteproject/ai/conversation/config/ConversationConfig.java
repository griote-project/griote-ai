package com.grioteproject.ai.conversation.config;

import com.grioteproject.ai.conversation.ConversationService;
import com.grioteproject.ai.conversation.application.ConversationRetention;
import com.grioteproject.ai.conversation.application.DefaultConversationService;
import com.grioteproject.ai.conversation.port.ConversationStore;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(ConversationProperties.class)
class ConversationConfig {

    @Bean
    ConversationService conversationService(ConversationStore store, Clock clock) {
        return new DefaultConversationService(store, clock);
    }

    @Bean
    ConversationRetention conversationRetention(ConversationStore store, Clock clock, ConversationProperties properties) {
        return new ConversationRetention(store, clock, properties.retentionDays());
    }
}
