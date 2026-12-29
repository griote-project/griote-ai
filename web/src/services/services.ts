import type { AssistantGateway } from "@/core/assistant/assistant-gateway"
import type { DomainContext } from "@/core/conversation/conversation"
import type { ConversationRepository } from "@/core/conversation/conversation-repository"
import { createAnnouncementGateway } from "@/infrastructure/assistant/announcement-gateway"
import { createBrowserConversationRepository } from "@/infrastructure/storage/browser-conversation-repository"
import { createMemoryConversationRepository } from "@/infrastructure/storage/memory-conversation-repository"

export interface Services extends DomainContext {
  assistant: AssistantGateway
  conversations: ConversationRepository
}

function browserStorage(): Storage | null {
  try {
    return typeof window === "undefined" ? null : window.localStorage
  } catch {
    return null
  }
}

/**
 * The composition root: the only place that picks implementations. Connecting the real
 * backend means changing the two lines below, nothing in the screens.
 */
export function createServices(): Services {
  const storage = browserStorage()
  return {
    assistant: createAnnouncementGateway(),
    conversations: storage ? createBrowserConversationRepository(storage) : createMemoryConversationRepository(),
    newId: () => crypto.randomUUID(),
    now: () => new Date(),
  }
}
