package com.grioteproject.ai.api.conversation;

import com.grioteproject.ai.conversation.ConversationThread;
import java.util.List;

public record ThreadResponse(ConversationResponse conversation, List<MessageResponse> messages) {

    static ThreadResponse of(ConversationThread thread) {
        return new ThreadResponse(ConversationResponse.of(thread.conversation()),
                thread.messages().stream().map(MessageResponse::of).toList());
    }
}
