import type { Message, RelatedLink } from "@/core/conversation/conversation"

export interface AssistantRequest {
  conversationId: string
  /** The whole thread, the new question last. */
  messages: readonly Message[]
}

/**
 * What an assistant sends while it answers. A real backend emits the same events over
 * Server-Sent Events or a WebSocket; new kinds of events are added here, never by changing
 * the existing ones.
 */
export type AssistantEvent =
  | { type: "text-delta"; text: string }
  | { type: "links"; links: readonly RelatedLink[] }
  /** Withdraws the text received so far: the assistant rewrites an answer that failed its checks. */
  | { type: "text-reset" }
  | { type: "done" }

export interface AssistantGateway {
  reply(request: AssistantRequest, signal: AbortSignal): AsyncIterable<AssistantEvent>
}
