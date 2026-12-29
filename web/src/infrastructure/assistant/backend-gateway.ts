import type { AssistantEvent, AssistantGateway, AssistantRequest } from "@/core/assistant/assistant-gateway"
import type { Feedback, SourceCitation, UserMessage } from "@/core/conversation/conversation"

import { readServerSentEvents, type ServerSentEvent } from "./sse"

interface BackendGatewayOptions {
  /** Where the Griote AI API is reached; by default the Next.js relay of `app/api/griote`. */
  baseUrl?: string
  fetch?: typeof fetch
  /** Local conversation id to the backend's; shared with the repository that loads the history. */
  remoteIds?: Map<string, string>
  /** How many times a cut stream is resumed before the answer is given up. */
  resumeAttempts?: number
}

const STREAM_HEADER = "x-griote-stream"

/**
 * The Griote AI backend (`backend/`), over its v1 API and Server-Sent Events.
 *
 * - Each local conversation gets one on the backend on its first question.
 * - A stream cut by the network is resumed from its last event id (`GET /v1/streams/{id}` with
 *   `Last-Event-ID`): the backend kept the answer going.
 * - Stopping aborts the request and tells the backend to stop generating (`DELETE`).
 */
export function createBackendGateway(options: BackendGatewayOptions = {}): AssistantGateway {
  const {
    baseUrl = "/api/griote",
    fetch: request = (input, init) => fetch(input, init),
    remoteIds = new Map<string, string>(),
    resumeAttempts = 2,
  } = options

  async function remoteConversation(localId: string, signal: AbortSignal): Promise<string> {
    const known = remoteIds.get(localId)
    if (known) return known
    const response = await request(`${baseUrl}/v1/conversations`, { method: "POST", signal })
    if (!response.ok) throw new Error(await problem(response))
    const { id } = (await response.json()) as { id: string }
    remoteIds.set(localId, id)
    return id
  }

  function stop(streamId: string) {
    // keepalive: sent even when the page is being left.
    void request(`${baseUrl}/v1/streams/${streamId}`, { method: "DELETE", keepalive: true }).catch(() => undefined)
  }

  return {
    async *reply(assistantRequest: AssistantRequest, signal: AbortSignal): AsyncIterable<AssistantEvent> {
      const question = [...assistantRequest.messages].reverse().find((message): message is UserMessage => message.role === "user")
      const conversationId = await remoteConversation(assistantRequest.conversationId, signal)
      let response = await request(`${baseUrl}/v1/conversations/${conversationId}/messages`, {
        method: "POST",
        headers: { "Content-Type": "application/json", Accept: "text/event-stream" },
        body: JSON.stringify({ content: question?.content ?? "" }),
        signal,
      })
      if (!response.ok || !response.body) {
        // A quota, a missing login or a validation error: the backend's French detail is what the user reads.
        yield { type: "text-delta", text: await problem(response) }
        yield { type: "done" }
        return
      }

      const streamId = response.headers.get(STREAM_HEADER)
      const onAbort = () => streamId && stop(streamId)
      signal.addEventListener("abort", onAbort, { once: true })
      let lastId = 0
      let resumes = 0
      try {
        while (true) {
          try {
            for await (const event of readServerSentEvents(response.body!, signal)) {
              if (event.id) lastId = Number(event.id) || lastId
              const outcome = translate(event)
              for (const translated of outcome.events) yield translated
              if (outcome.error) throw new BackendError(outcome.error)
              if (outcome.finished) return
            }
            // The body ended without a final event: the connection was cut.
            throw new Error("stream ended early")
          } catch (error) {
            if (signal.aborted || error instanceof BackendError || !streamId || resumes >= resumeAttempts) throw error
            resumes++
            const resumed = await request(`${baseUrl}/v1/streams/${streamId}`, {
              headers: { Accept: "text/event-stream", "Last-Event-ID": String(lastId) },
              signal,
            }).catch(() => null)
            if (!resumed?.ok || !resumed.body) throw error
            response = resumed
          }
        }
      } finally {
        signal.removeEventListener("abort", onAbort)
      }
    },

    async rate({ conversationId, remoteId, feedback }: { conversationId: string; remoteId: string; feedback: Feedback }) {
      const remote = remoteIds.get(conversationId) ?? conversationId
      const response = await request(`${baseUrl}/v1/conversations/${remote}/messages/${remoteId}/feedback`, {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ rating: feedback }),
      })
      if (!response.ok) throw new Error(await problem(response))
    },
  }
}

class BackendError extends Error {}

interface Translation {
  events: AssistantEvent[]
  finished?: boolean
  error?: string
}

/** One backend event to what the screens understand (`AssistantEvent`). */
export function translate(event: ServerSentEvent): Translation {
  const data = JSON.parse(event.data) as Record<string, unknown>
  switch (event.event) {
    case "notice":
      return { events: [{ type: "text-delta", text: `_${String(data.message)}_\n\n` }] }
    case "sources":
      return { events: [{ type: "sources", sources: citations(data.sources) }] }
    case "delta":
      return { events: [{ type: "text-delta", text: String(data.text) }] }
    case "retract":
      return { events: [{ type: "text-reset" }] }
    case "refused":
      return { events: [{ type: "text-delta", text: String(data.message) }, ...stored(data), { type: "done" }], finished: true }
    case "error":
      return { events: [{ type: "text-delta", text: String(data.message) }], error: String(data.code) }
    case "done":
      return { events: [...stored(data), { type: "done" }], finished: true }
    default:
      return { events: [] }
  }
}

function stored(data: Record<string, unknown>): AssistantEvent[] {
  return typeof data.messageId === "string" ? [{ type: "stored", remoteId: data.messageId }] : []
}

function citations(value: unknown): SourceCitation[] {
  if (!Array.isArray(value)) return []
  return value.flatMap((item) => {
    const source = item as Partial<Record<keyof SourceCitation, unknown>>
    if (typeof source.number !== "number" || typeof source.title !== "string") return []
    return [
      {
        number: source.number,
        title: source.title,
        locator: typeof source.locator === "string" ? source.locator : null,
        url: typeof source.url === "string" && /^https?:\/\//.test(source.url) ? source.url : null,
      },
    ]
  })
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
