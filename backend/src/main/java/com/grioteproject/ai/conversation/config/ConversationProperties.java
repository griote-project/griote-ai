package com.grioteproject.ai.conversation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code retentionDays}: days an inactive conversation is kept; 0 keeps them all. */
@ConfigurationProperties("griote.conversation")
record ConversationProperties(@DefaultValue("0") int retentionDays) {
}
