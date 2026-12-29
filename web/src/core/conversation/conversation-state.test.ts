import { describe, expect, it } from "vitest"

import { fakeContext } from "@/test/fixtures"

import { createAssistantMessage, createConversation, createUserMessage, type Conversation } from "./conversation"
import {
  conversationReducer,
  initialConversationState,
  selectConversations,
  selectHasActiveReply,
  type ConversationState,
} from "./conversation-state"

function conversationAt(id: string, updatedAt: string): Conversation {
  return { id, title: id, createdAt: updatedAt, updatedAt, messages: [] }
}

function withConversation(): { state: ConversationState; conversation: Conversation; context: ReturnType<typeof fakeContext> } {
  const context = fakeContext()
  const conversation = createConversation(createUserMessage("Question", context), context)
  const state = conversationReducer(initialConversationState, { type: "conversation/created", conversation })
  return { state, conversation, context }
}

describe("conversationReducer", () => {
  it("loads stored conversations newest first", () => {
    const state = conversationReducer(initialConversationState, {
      type: "conversations/loaded",
      conversations: [conversationAt("old", "2026-01-01T00:00:00Z"), conversationAt("new", "2026-02-01T00:00:00Z")],
    })
    expect(state.loaded).toBe(true)
    expect(state.order).toEqual(["new", "old"])
  })

  it("keeps a conversation started before the stored ones arrived", () => {
    const { state, conversation } = withConversation()
    const stale = { ...conversation, title: "stale copy" }
    const next = conversationReducer(state, {
      type: "conversations/loaded",
      conversations: [stale, conversationAt("stored", "2025-01-01T00:00:00Z")],
    })
    expect(next.order).toEqual([conversation.id, "stored"])
    expect(next.byId[conversation.id]).toBe(conversation)
  })

  it("moves a conversation to the top when a message is appended", () => {
    const { state, conversation, context } = withConversation()
    const other = createConversation(createUserMessage("Autre", context), context)
    const withTwo = conversationReducer(state, { type: "conversation/created", conversation: other })
    expect(withTwo.order[0]).toBe(other.id)

    const message = createUserMessage("Suite", context)
    const next = conversationReducer(withTwo, { type: "message/appended", conversationId: conversation.id, message })
    expect(next.order[0]).toBe(conversation.id)
    expect(next.byId[conversation.id].messages.at(-1)).toBe(message)
    expect(next.byId[conversation.id].updatedAt).toBe(message.createdAt)
  })

  it("streams text, links and status into the assistant message", () => {
    const { state, conversation, context } = withConversation()
    const reply = createAssistantMessage(context)
    const ids = { conversationId: conversation.id, messageId: reply.id }

    let next = conversationReducer(state, { type: "message/appended", conversationId: conversation.id, message: reply })
    expect(selectHasActiveReply(next)).toBe(true)

    next = conversationReducer(next, { type: "assistant/text-appended", ...ids, text: "Bon" })
    next = conversationReducer(next, { type: "assistant/text-appended", ...ids, text: "jour" })
    next = conversationReducer(next, { type: "assistant/links-received", ...ids, links: [{ label: "L", description: "D", href: "/" }] })
    next = conversationReducer(next, { type: "assistant/status-changed", ...ids, status: "done", at: "2026-03-01T00:00:00Z" })

    const message = next.byId[conversation.id].messages.at(-1)
    expect(message).toMatchObject({ content: "Bonjour", status: "done", links: [{ label: "L" }] })
    expect(next.byId[conversation.id].updatedAt).toBe("2026-03-01T00:00:00Z")
    expect(selectHasActiveReply(next)).toBe(false)
  })

  it("receives sources and the stored id, rates, withdraws a rating, and removes an answer", () => {
    const { state, conversation, context } = withConversation()
    const answer = createAssistantMessage(context)
    const conversationId = conversation.id
    const messageId = answer.id
    let next = conversationReducer(state, { type: "message/appended", conversationId, message: answer })
    next = conversationReducer(next, {
      type: "assistant/sources-received",
      conversationId,
      messageId,
      sources: [{ number: 1, title: "Fraude", locator: "p. 3", url: null }],
    })
    next = conversationReducer(next, { type: "assistant/stored", conversationId, messageId, remoteId: "r1" })
    next = conversationReducer(next, { type: "assistant/rated", conversationId, messageId, feedback: "up" })
    const rated = next.byId[conversationId]?.messages.at(-1)
    expect(rated).toMatchObject({ remoteId: "r1", feedback: "up", sources: [{ number: 1, locator: "p. 3" }] })

    next = conversationReducer(next, { type: "assistant/rated", conversationId, messageId, feedback: null })
    expect(next.byId[conversationId]?.messages.at(-1)).not.toHaveProperty("feedback")

    next = conversationReducer(next, { type: "message/removed", conversationId, messageId })
    expect(next.byId[conversationId]?.messages.map((message) => message.id)).not.toContain(messageId)
  })

  it("deletes a conversation", () => {
    const { state, conversation } = withConversation()
    const next = conversationReducer(state, { type: "conversation/deleted", conversationId: conversation.id })
    expect(next.order).toEqual([])
    expect(next.byId[conversation.id]).toBeUndefined()
    expect(selectConversations(next)).toEqual([])
  })

  it("returns the same state for unknown ids", () => {
    const { state, context } = withConversation()
    expect(conversationReducer(state, { type: "conversation/deleted", conversationId: "missing" })).toBe(state)
    expect(
      conversationReducer(state, { type: "message/appended", conversationId: "missing", message: createUserMessage("x", context) }),
    ).toBe(state)
  })
})
