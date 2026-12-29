import { describe, expect, it } from "vitest"

import type { AssistantEvent } from "@/core/assistant/assistant-gateway"
import type { Message } from "@/core/conversation/conversation"

import { createBackendGateway } from "./backend-gateway"
import { readServerSentEvents } from "./sse"

function stream(...chunks: string[]): ReadableStream<Uint8Array> {
  const encoder = new TextEncoder()
  return new ReadableStream({
    start(controller) {
      chunks.forEach((chunk) => controller.enqueue(encoder.encode(chunk)))
      controller.close()
    },
  })
}

const question: Message = { id: "q1", role: "user", content: "Quels travaux sur la fraude ?", createdAt: "2026-12-29T10:00:00Z" }

async function collect(events: AsyncIterable<AssistantEvent>): Promise<AssistantEvent[]> {
  const all: AssistantEvent[] = []
  for await (const event of events) all.push(event)
  return all
}

function backend(sse: string, calls: string[] = []) {
  return createBackendGateway({
    baseUrl: "/api/griote",
    fetch: async (input) => {
      calls.push(String(input))
      return String(input).endsWith("/v1/conversations")
        ? Response.json({ id: "remote-1" }, { status: 201 })
        : new Response(stream(sse), { headers: { "Content-Type": "text/event-stream" } })
    },
  })
}

describe("readServerSentEvents", () => {
  it("reads events split across chunks, and skips comments", async () => {
    const events = []
    for await (const event of readServerSentEvents(stream(": ping\n\nid:1\nevent:delta\nda", 'ta: {"text":"Bon"}\n\nevent:done\ndata: {}\n\n'))) {
      events.push(event)
    }
    expect(events).toEqual([
      { event: "delta", data: '{"text":"Bon"}' },
      { event: "done", data: "{}" },
    ])
  })
})

describe("createBackendGateway", () => {
  it("opens one remote conversation, streams the answer, then lists its sources", async () => {
    const calls: string[] = []
    const sse = [
      'event:sources\ndata: {"sources":[{"number":1,"sourceId":"local:a","title":"Fraude","locator":"Méthode","url":null}]}\n\n',
      'event:delta\ndata: {"text":"Voir [1]."}\n\n',
      'event:done\ndata: {"messageId":"m","outcome":"ANSWERED","sources":[]}\n\n',
    ].join("")
    const gateway = backend(sse, calls)

    const events = await collect(gateway.reply({ conversationId: "local-1", messages: [question] }, new AbortController().signal))
    await collect(gateway.reply({ conversationId: "local-1", messages: [question] }, new AbortController().signal))

    expect(events[0]).toEqual({ type: "text-delta", text: "Voir [1]." })
    expect(events[1]).toEqual({ type: "text-delta", text: "\n\n**Sources**\n\n1. Fraude — Méthode" })
    expect(events.at(-1)).toEqual({ type: "done" })
    expect(calls.filter((call) => call.endsWith("/v1/conversations"))).toHaveLength(1)
    expect(calls).toContain("/api/griote/v1/conversations/remote-1/messages")
  })

  it("withdraws a retracted answer and shows a refusal", async () => {
    const sse = 'event:delta\ndata: {"text":"Faux"}\n\nevent:retract\ndata: {"reason":"x"}\n\nevent:refused\ndata: {"message":"Refus motivé."}\n\n'

    const events = await collect(backend(sse).reply({ conversationId: "local-2", messages: [question] }, new AbortController().signal))

    expect(events).toEqual([
      { type: "text-delta", text: "Faux" },
      { type: "text-reset" },
      { type: "text-delta", text: "Refus motivé." },
      { type: "done" },
    ])
  })

  it("shows the backend's French detail when the request is refused, such as a used-up quota", async () => {
    const gateway = createBackendGateway({
      fetch: async (input) =>
        String(input).endsWith("/v1/conversations")
          ? Response.json({ id: "remote-3" }, { status: 201 })
          : Response.json({ detail: "Vous avez posé 100 questions en 24 heures." }, { status: 429 }),
    })

    const events = await collect(gateway.reply({ conversationId: "local-3", messages: [question] }, new AbortController().signal))

    expect(events).toEqual([{ type: "text-delta", text: "Vous avez posé 100 questions en 24 heures." }, { type: "done" }])
  })
})
