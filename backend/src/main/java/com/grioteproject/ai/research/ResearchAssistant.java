package com.grioteproject.ai.research;

import com.grioteproject.ai.identity.CurrentUser;
import com.grioteproject.ai.orchestration.AnswerSink;

/** The research use cases (dossier, section 5). The MVP has one: ask a question in a conversation. */
public interface ResearchAssistant {

    /**
     * Checks that the user may ask one more question, before anything is opened or recorded.
     *
     * @throws QuotaExceededException when the quota of the window is used up
     */
    void admit(CurrentUser user);

    /**
     * Records the question, has it answered, records the answer and its trace.
     *
     * @throws com.grioteproject.ai.conversation.ConversationNotFoundException before anything is recorded
     * @throws QuotaExceededException before anything is recorded
     */
    Exchange ask(AskQuestion command, AnswerSink sink);

    /** False when the answer is not one of the user's in that conversation. */
    boolean rate(CurrentUser user, java.util.UUID conversationId, java.util.UUID answerId, Rating rating);
}
