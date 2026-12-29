import { describe, expect, it } from "vitest"

import type { AssistantEvent } from "@/core/assistant/assistant-gateway"
import type { Message } from "@/core/conversation/conversation"
import { GRIOTE_PROJECT } from "@/config/site"

import { ANNOUNCEMENT_LINKS, buildAnnouncement, escapeMarkdown } from "./announcement-content"
import { createAnnouncementGateway } from "./announcement-gateway"
import { chunkText } from "./text-stream"

const noSleep = async () => {}

function userMessage(content: string): Message {
  return { id: content, role: "user", content, createdAt: "2026-01-01T00:00:00Z" }
}

async function replyTo(messages: Message[]) {
  const gateway = createAnnouncementGateway({ sleep: noSleep })
  const events: AssistantEvent[] = []
  for await (const event of gateway.reply({ conversationId: "c1", messages }, new AbortController().signal)) {
    events.push(event)
  }
  return events
}

describe("announcement gateway", () => {
  it("streams the announcement, then the links, then done", async () => {
    const events = await replyTo([userMessage("Comment choisir une méthode ?")])
    const text = events.flatMap((event) => (event.type === "text-delta" ? [event.text] : [])).join("")

    expect(text).toBe(buildAnnouncement("Comment choisir une méthode ?"))
    expect(events.at(-2)).toEqual({ type: "links", links: ANNOUNCEMENT_LINKS })
    expect(events.at(-1)).toEqual({ type: "done" })
  })

  it("answers the latest question", async () => {
    const events = await replyTo([userMessage("Première"), userMessage("Seconde")])
    const text = events.flatMap((event) => (event.type === "text-delta" ? [event.text] : [])).join("")
    expect(text).toContain("« Seconde »")
  })

  it("stops when aborted", async () => {
    const controller = new AbortController()
    const gateway = createAnnouncementGateway({
      sleep: async (_ms, signal) => {
        if (signal.aborted) throw signal.reason
      },
    })
    const events: AssistantEvent[] = []
    await expect(async () => {
      for await (const event of gateway.reply({ conversationId: "c1", messages: [userMessage("Q")] }, controller.signal)) {
        events.push(event)
        controller.abort()
      }
    }).rejects.toBeDefined()
    expect(events).toHaveLength(1)
  })
})

describe("buildAnnouncement", () => {
  it("presents Griote Project, its address and Griote AI", () => {
    const text = buildAnnouncement("Question")
    expect(text).toContain(`## ${GRIOTE_PROJECT.name}`)
    expect(text).toContain(GRIOTE_PROJECT.url)
    expect(text).toContain("## Griote AI")
    expect(text).toContain("en cours de développement")
  })

  it("does not let the question inject Markdown", () => {
    const text = buildAnnouncement("[clic](https://exemple.test) **gras**")
    expect(text).not.toContain("[clic](https://exemple.test)")
    expect(text).toContain("\\[clic\\]\\(https://exemple\\.test\\)")
  })

  it("falls back when the question is empty", () => {
    expect(buildAnnouncement("  ")).toContain("répondre à votre question")
  })
})

describe("escapeMarkdown", () => {
  it("escapes Markdown control characters", () => {
    expect(escapeMarkdown("# *a* _b_ `c` <d>")).toBe("\\# \\*a\\* \\_b\\_ \\`c\\` \\<d\\>")
  })

  it("leaves plain text alone", () => {
    expect(escapeMarkdown("Une question simple")).toBe("Une question simple")
  })
})

describe("chunkText", () => {
  it("keeps every character, line breaks included", () => {
    const text = "Un deux trois\n\nquatre cinq"
    const chunks = chunkText(text, 2)
    expect(chunks.join("")).toBe(text)
    expect(chunks).toHaveLength(3)
  })
})
