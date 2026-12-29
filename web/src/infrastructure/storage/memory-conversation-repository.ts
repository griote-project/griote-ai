import type { Conversation } from "@/core/conversation/conversation"
import type { ConversationRepository } from "@/core/conversation/conversation-repository"

/** For tests and for browsers without storage: lives as long as the page. */
export function createMemoryConversationRepository(initial: Conversation[] = []): ConversationRepository {
  let stored = [...initial]
  return {
    async load() {
      return [...stored]
    },
    async save(conversations) {
      stored = [...conversations]
    },
  }
}
