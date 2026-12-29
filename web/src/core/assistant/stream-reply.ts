import type { ConversationAction } from "@/core/conversation/conversation-state"

import type { AssistantGateway, AssistantRequest } from "./assistant-gateway"

interface StreamReplyInput {
  gateway: AssistantGateway
  request: AssistantRequest
  /** The assistant message, already in the thread, that receives the answer. */
  messageId: string
  signal: AbortSignal
  dispatch: (action: ConversationAction) => void
  now: () => Date
}

/** Turns the events of any assistant into state changes. Knows nothing of React or of the network. */
export async function streamReply({ gateway, request, messageId, signal, dispatch, now }: StreamReplyInput): Promise<void> {
  const { conversationId } = request
  const finish = (status: "done" | "stopped" | "failed") =>
    dispatch({ type: "assistant/status-changed", conversationId, messageId, status, at: now().toISOString() })

  try {
    for await (const event of gateway.reply(request, signal)) {
      if (signal.aborted) break
      switch (event.type) {
        case "text-delta":
          dispatch({ type: "assistant/text-appended", conversationId, messageId, text: event.text })
          break
        case "text-reset":
          dispatch({ type: "assistant/text-reset", conversationId, messageId })
          break
        case "sources":
          dispatch({ type: "assistant/sources-received", conversationId, messageId, sources: event.sources })
          break
        case "stored":
          dispatch({ type: "assistant/stored", conversationId, messageId, remoteId: event.remoteId })
          break
        case "links":
          dispatch({ type: "assistant/links-received", conversationId, messageId, links: event.links })
          break
        case "done":
          finish("done")
          return
      }
    }
    finish(signal.aborted ? "stopped" : "done")
  } catch {
    finish(signal.aborted ? "stopped" : "failed")
  }
}
