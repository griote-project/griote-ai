import type { AssistantEvent, AssistantGateway, AssistantRequest } from "@/core/assistant/assistant-gateway"
import type { UserMessage } from "@/core/conversation/conversation"

import { readServerSentEvents } from "./sse"

interface BackendGatewayOptions {
  /** Where the Griote AI API is reached; by default the Next.js relay of `app/api/griote`. */
  baseUrl?: string
  fetch?: typeof fetch
}

interface SourceRef {
  number: number
  title: string
  locator?: string | null
  url?: string | null
}

/**
 * The Griote AI backend (`backend/`), over its v1 API and Server-Sent Events. The backend keeps
 * its own conversations: each local conversation gets one there on its first question.
 */
export function createBackendGateway(options: BackendGatewayOptions = {}): AssistantGateway {
  const { baseUrl = "/api/griote", fetch: request = (input, init) => fetch(input, init) } = options
  const remoteIds = new Map<string, string>()

  async function remoteConversation(localId: string, signal: AbortSignal): Promise<string> {
    const known = remoteIds.get(localId)
    if (known) return known
    const response = await request(`${baseUrl}/v1/conversations`, { method: "POST", signal })
    if (!response.ok) throw new Error(await problem(response))
    const { id } = (await response.json()) as { id: string }
    remoteIds.set(localId, id)
    return id
  }

  return {
    async *reply(assistantRequest: AssistantRequest, signal: AbortSignal): AsyncIterable<AssistantEvent> {
      const question = [...assistantRequest.messages].reverse().find((message): message is UserMessage => message.role === "user")
      const conversationId = await remoteConversation(assistantRequest.conversationId, signal)
      const response = await request(`${baseUrl}/v1/conversations/${conversationId}/messages`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Accept: "text/event-stream" },
        body: JSON.stringify({ content: question?.content ?? "" }),
        signal,
      })
      if (!response.ok || !response.body) {
        // A quota or a validation error: the backend's French detail is what the user reads.
        yield { type: "text-delta", text: await problem(response) }
        yield { type: "done" }
        return
      }

      let sources: SourceRef[] = []
      for await (const event of readServerSentEvents(response.body, signal)) {
        const data = JSON.parse(event.data) as Record<string, unknown>
        switch (event.event) {
          case "notice":
            yield { type: "text-delta", text: `_${String(data.message)}_\n\n` }
            break
          case "sources":
            sources = data.sources as SourceRef[]
            break
          case "delta":
            yield { type: "text-delta", text: String(data.text) }
            break
          case "retract":
            yield { type: "text-reset" }
            break
          case "refused":
            yield { type: "text-delta", text: String(data.message) }
            yield { type: "done" }
            return
          case "error":
            yield { type: "text-delta", text: String(data.message) }
            throw new Error(String(data.code))
          case "done":
            if (sources.length) yield { type: "text-delta", text: sourcesSection(sources) }
            yield { type: "done" }
            return
        }
      }
    },
  }
}

/** The sources the answer cites as [n], listed under it. */
export function sourcesSection(sources: readonly SourceRef[]): string {
  const lines = sources.map((source) => {
    const title = source.url ? `[${source.title}](${source.url})` : source.title
    return `${source.number}. ${title}${source.locator ? ` — ${source.locator}` : ""}`
  })
  return `\n\n**Sources**\n\n${lines.join("\n")}`
}

async function problem(response: Response): Promise<string> {
  try {
    const body = (await response.json()) as { detail?: string }
    if (body.detail) return body.detail
  } catch {
    // Not a problem document: fall back to the status.
  }
  return `Le service Griote AI a répondu ${response.status}.`
}
