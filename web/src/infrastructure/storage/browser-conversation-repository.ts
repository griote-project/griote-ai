import type { Conversation } from "@/core/conversation/conversation"
import type { ConversationRepository } from "@/core/conversation/conversation-repository"

type KeyValueStorage = Pick<Storage, "getItem" | "setItem">

interface StoredConversations {
  version: 1
  conversations: Conversation[]
}

const DEFAULT_KEY = "griote-ai:conversations"
const DEFAULT_LIMIT = 50

function isConversation(value: unknown): value is Conversation {
  if (typeof value !== "object" || value === null) return false
  const candidate = value as Record<string, unknown>
  return typeof candidate.id === "string" && typeof candidate.title === "string" && Array.isArray(candidate.messages)
}

/**
 * Keeps conversations in the browser. Storage is injected, so the same code runs on
 * localStorage, sessionStorage or a fake in tests. Bad or older data is dropped, never thrown.
 */
export function createBrowserConversationRepository(
  storage: KeyValueStorage,
  { key = DEFAULT_KEY, limit = DEFAULT_LIMIT }: { key?: string; limit?: number } = {},
): ConversationRepository {
  return {
    async load() {
      try {
        const raw = storage.getItem(key)
        if (!raw) return []
        const parsed = JSON.parse(raw) as Partial<StoredConversations>
        if (parsed.version !== 1 || !Array.isArray(parsed.conversations)) return []
        return parsed.conversations.filter(isConversation)
      } catch {
        return []
      }
    },
    async save(conversations) {
      const payload: StoredConversations = { version: 1, conversations: conversations.slice(0, limit) }
      try {
        storage.setItem(key, JSON.stringify(payload))
      } catch {
        // Storage full or blocked (private mode): the session goes on without being kept.
      }
    },
  }
}
