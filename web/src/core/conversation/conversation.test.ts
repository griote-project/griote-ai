import { describe, expect, it } from "vitest"

import { fakeContext } from "@/test/fixtures"

import { createAssistantMessage, createConversation, createUserMessage, deriveTitle, isStreaming } from "./conversation"

describe("deriveTitle", () => {
  it("collapses whitespace", () => {
    expect(deriveTitle("  Une   question\nsur deux lignes ")).toBe("Une question sur deux lignes")
  })

  it("shortens long questions with an ellipsis", () => {
    const title = deriveTitle("a".repeat(100))
    expect(title).toHaveLength(54)
    expect(title.endsWith("…")).toBe(true)
  })

  it("names an empty conversation", () => {
    expect(deriveTitle("   ")).toBe("Nouvelle conversation")
  })
})

describe("conversation factories", () => {
  it("builds a conversation from its first message", () => {
    const context = fakeContext()
    const message = createUserMessage("  Bonjour  ", context)
    const conversation = createConversation(message, context)

    expect(message.content).toBe("Bonjour")
    expect(conversation.title).toBe("Bonjour")
    expect(conversation.messages).toEqual([message])
    expect(conversation.updatedAt).toBe(message.createdAt)
  })

  it("reports a streaming reply only when the last message is one", () => {
    const context = fakeContext()
    const conversation = createConversation(createUserMessage("Question", context), context)
    expect(isStreaming(conversation)).toBe(false)

    const reply = createAssistantMessage(context)
    expect(isStreaming({ ...conversation, messages: [...conversation.messages, reply] })).toBe(true)
    expect(isStreaming({ ...conversation, messages: [...conversation.messages, { ...reply, status: "done" }] })).toBe(false)
    expect(isStreaming(undefined)).toBe(false)
  })
})
