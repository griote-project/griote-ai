import type { Conversation, Message } from "@/core/conversation/conversation"
import type { ConversationRepository } from "@/core/conversation/conversation-repository"

interface BackendRepositoryOptions {
  baseUrl?: string
  fetch?: typeof fetch
  /** Filled with the conversations read, so the gateway asks the next question in the same one. */
  remoteIds: Map<string, string>
  /** Threads read at load: the most recent ones, in parallel. */
  limit?: number
}

interface RemoteConversation {
  id: string
  title: string
  createdAt: string
  updatedAt: string
}

interface RemoteThread {
  conversation: RemoteConversation
  messages: { id: string; role: "user" | "assistant"; content: string; createdAt: string }[]
}

/**
 * The history kept by the Griote AI backend: the same conversations on every device. Saving is
 * the backend's job, done as each answer is stored; deleting is a call.
 */
export function createBackendConversationRepository(options: BackendRepositoryOptions): ConversationRepository {
  const { baseUrl = "/api/griote", fetch: request = (input, init) => fetch(input, init), remoteIds, limit = 30 } = options

  async function thread(summary: RemoteConversation): Promise<Conversation | null> {
    const response = await request(`${baseUrl}/v1/conversations/${summary.id}`, { headers: { Accept: "application/json" } })
    if (!response.ok) return null
    const remote = (await response.json()) as RemoteThread
    remoteIds.set(summary.id, summary.id)
    return {
      id: summary.id,
      title: summary.title,
      createdAt: summary.createdAt,
      updatedAt: summary.updatedAt,
      messages: remote.messages.map(
        (message): Message =>
          message.role === "user"
            ? { id: message.id, role: "user", content: message.content, createdAt: message.createdAt }
            : { id: message.id, role: "assistant", content: message.content, links: [], remoteId: message.id, status: "done", createdAt: message.createdAt },
      ),
    }
  }

  return {
    async load() {
      const response = await request(`${baseUrl}/v1/conversations?limit=${limit}`, { headers: { Accept: "application/json" } }).catch(() => null)
      // Not signed in, or the service is down: an empty history, the screens say the rest.
      if (!response?.ok) return []
      const summaries = (await response.json()) as RemoteConversation[]
      const threads = await Promise.all(summaries.map((summary) => thread(summary).catch(() => null)))
      return threads.filter((conversation): conversation is Conversation => conversation !== null)
    },
    async save() {
      // Each question and answer is stored by the backend as it happens.
    },
    async remove(conversationId: string) {
      const remote = remoteIds.get(conversationId)
      if (!remote) return
      await request(`${baseUrl}/v1/conversations/${remote}`, { method: "DELETE" })
      remoteIds.delete(conversationId)
    },
  }
}
