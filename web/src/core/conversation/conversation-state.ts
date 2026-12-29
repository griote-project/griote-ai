import type { AssistantMessage, AssistantStatus, Conversation, Feedback, Message, RelatedLink, SourceCitation } from "./conversation"

/**
 * Every change to the conversations goes through this reducer. Actions are plain data, so
 * they can be logged, replayed or sent to a server without change.
 */
export type ConversationAction =
  | { type: "conversations/loaded"; conversations: readonly Conversation[] }
  | { type: "conversation/created"; conversation: Conversation }
  | { type: "conversation/deleted"; conversationId: string }
  | { type: "message/appended"; conversationId: string; message: Message }
  | { type: "assistant/text-appended"; conversationId: string; messageId: string; text: string }
  | { type: "assistant/text-reset"; conversationId: string; messageId: string }
  | { type: "assistant/links-received"; conversationId: string; messageId: string; links: readonly RelatedLink[] }
  | { type: "assistant/sources-received"; conversationId: string; messageId: string; sources: readonly SourceCitation[] }
  | { type: "assistant/stored"; conversationId: string; messageId: string; remoteId: string }
  /** null withdraws a rating the service did not record. */
  | { type: "assistant/rated"; conversationId: string; messageId: string; feedback: Feedback | null }
  | { type: "message/removed"; conversationId: string; messageId: string }
  | { type: "assistant/status-changed"; conversationId: string; messageId: string; status: AssistantStatus; at: string }

export interface ConversationState {
  /** False until stored conversations have been read; screens wait for it before saying "not found". */
  readonly loaded: boolean
  /** Most recently updated first. */
  readonly order: readonly string[]
  readonly byId: Readonly<Record<string, Conversation>>
}

export const initialConversationState: ConversationState = { loaded: false, order: [], byId: {} }

function update(state: ConversationState, id: string, change: (conversation: Conversation) => Conversation): ConversationState {
  const current = state.byId[id]
  if (!current) return state
  return { ...state, byId: { ...state.byId, [id]: change(current) } }
}

function updateAssistant(
  state: ConversationState,
  conversationId: string,
  messageId: string,
  change: (message: AssistantMessage) => AssistantMessage,
): ConversationState {
  return update(state, conversationId, (conversation) => ({
    ...conversation,
    messages: conversation.messages.map((message) =>
      message.id === messageId && message.role === "assistant" ? change(message) : message,
    ),
  }))
}

function moveToTop(order: readonly string[], id: string): string[] {
  return [id, ...order.filter((existing) => existing !== id)]
}

export function conversationReducer(state: ConversationState, action: ConversationAction): ConversationState {
  switch (action.type) {
    case "conversations/loaded": {
      const sorted = [...action.conversations].sort((a, b) => b.updatedAt.localeCompare(a.updatedAt))
      const known = new Set(state.order)
      const loaded = sorted.filter((conversation) => !known.has(conversation.id))
      return {
        loaded: true,
        order: [...state.order, ...loaded.map((conversation) => conversation.id)],
        byId: { ...Object.fromEntries(loaded.map((conversation) => [conversation.id, conversation])), ...state.byId },
      }
    }
    case "conversation/created":
      return {
        ...state,
        order: moveToTop(state.order, action.conversation.id),
        byId: { ...state.byId, [action.conversation.id]: action.conversation },
      }
    case "conversation/deleted": {
      if (!state.byId[action.conversationId]) return state
      const byId = { ...state.byId }
      delete byId[action.conversationId]
      return { ...state, order: state.order.filter((id) => id !== action.conversationId), byId }
    }
    case "message/appended": {
      const next = update(state, action.conversationId, (conversation) => ({
        ...conversation,
        updatedAt: action.message.createdAt,
        messages: [...conversation.messages, action.message],
      }))
      return next === state ? state : { ...next, order: moveToTop(next.order, action.conversationId) }
    }
    case "assistant/text-appended":
      return updateAssistant(state, action.conversationId, action.messageId, (message) => ({
        ...message,
        content: message.content + action.text,
      }))
    case "assistant/text-reset":
      return updateAssistant(state, action.conversationId, action.messageId, (message) => ({ ...message, content: "" }))
    case "assistant/sources-received":
      return updateAssistant(state, action.conversationId, action.messageId, (message) => ({ ...message, sources: action.sources }))
    case "assistant/stored":
      return updateAssistant(state, action.conversationId, action.messageId, (message) => ({ ...message, remoteId: action.remoteId }))
    case "assistant/rated":
      return updateAssistant(state, action.conversationId, action.messageId, (message) => {
        if (action.feedback) return { ...message, feedback: action.feedback }
        const withoutFeedback = { ...message }
        delete withoutFeedback.feedback
        return withoutFeedback
      })
    case "message/removed":
      return update(state, action.conversationId, (conversation) => ({
        ...conversation,
        messages: conversation.messages.filter((message) => message.id !== action.messageId),
      }))
    case "assistant/links-received":
      return updateAssistant(state, action.conversationId, action.messageId, (message) => ({ ...message, links: action.links }))
    case "assistant/status-changed": {
      const next = updateAssistant(state, action.conversationId, action.messageId, (message) => ({ ...message, status: action.status }))
      return update(next, action.conversationId, (conversation) => ({ ...conversation, updatedAt: action.at }))
    }
  }
}

export function selectConversations(state: ConversationState): Conversation[] {
  return state.order.flatMap((id) => {
    const conversation = state.byId[id]
    return conversation ? [conversation] : []
  })
}

export function selectHasActiveReply(state: ConversationState): boolean {
  return Object.values(state.byId).some((conversation) => {
    const last = conversation.messages.at(-1)
    return last?.role === "assistant" && last.status === "streaming"
  })
}
