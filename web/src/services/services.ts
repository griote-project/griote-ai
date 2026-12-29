import type { SessionGateway } from "@/core/account/session"
import type { AssistantGateway } from "@/core/assistant/assistant-gateway"
import type { DomainContext } from "@/core/conversation/conversation"
import type { ConversationRepository } from "@/core/conversation/conversation-repository"
import { createSessionClient } from "@/infrastructure/account/session-client"
import { createAnnouncementGateway } from "@/infrastructure/assistant/announcement-gateway"
import { createBackendGateway } from "@/infrastructure/assistant/backend-gateway"
import { createBackendConversationRepository } from "@/infrastructure/storage/backend-conversation-repository"
import { createBrowserConversationRepository } from "@/infrastructure/storage/browser-conversation-repository"
import { createMemoryConversationRepository } from "@/infrastructure/storage/memory-conversation-repository"

export interface Services extends DomainContext {
  assistant: AssistantGateway
  conversations: ConversationRepository
  /** preview: the announcement of the preview; backend: the Griote AI service answers. */
  assistantMode: "preview" | "backend"
  /** Signing in with a Griote Project account; null in the preview, which needs none. */
  session: SessionGateway | null
}

function browserStorage(): Storage | null {
  try {
    return typeof window === "undefined" ? null : window.localStorage
  } catch {
    return null
  }
}

/**
 * The composition root: the only place that picks implementations. NEXT_PUBLIC_GRIOTE_ASSISTANT
 * chooses the assistant: "backend" for the Griote AI service (through the development relay of
 * app/api/griote), anything else for the announcement of the preview.
 */
export function createServices(): Services {
  const storage = browserStorage()
  const backend = process.env.NEXT_PUBLIC_GRIOTE_ASSISTANT === "backend"
  // Shared: the history loaded from the backend tells the gateway which backend conversation each one is.
  const remoteIds = new Map<string, string>()
  return {
    assistant: backend ? createBackendGateway({ remoteIds }) : createAnnouncementGateway(),
    conversations: backend
      ? createBackendConversationRepository({ remoteIds })
      : storage
        ? createBrowserConversationRepository(storage)
        : createMemoryConversationRepository(),
    assistantMode: backend ? "backend" : "preview",
    session: backend ? createSessionClient() : null,
    newId: () => crypto.randomUUID(),
    now: () => new Date(),
  }
}
