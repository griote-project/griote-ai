package com.grioteproject.ai.research;

import com.grioteproject.ai.orchestration.AnswerSink;

/** The research use cases (dossier, section 5). The MVP has one: ask a question in a conversation. */
public interface ResearchAssistant {

    /**
     * Records the question, has it answered, records the answer and its trace.
     *
     * @throws com.grioteproject.ai.conversation.ConversationNotFoundException before anything is recorded
     */
    Exchange ask(AskQuestion command, AnswerSink sink);
}
