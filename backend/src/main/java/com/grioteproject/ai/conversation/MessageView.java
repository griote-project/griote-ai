package com.grioteproject.ai.conversation;

import java.time.Instant;
import java.util.UUID;

public record MessageView(UUID id, MessageRole role, String content, Instant createdAt) {
}
