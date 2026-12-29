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
  it("reads events split across chunks, with their ids, and skips comments", async () => {
    const events = []
    for await (const event of readServerSentEvents(stream(": ping\n\nid:1\nevent:delta\nda", 'ta: {"text":"Bon"}\n\nevent:done\ndata: {}\n\n'))) {
      events.push(event)
    }
    expect(events).toEqual([
      { event: "delta", data: '{"text":"Bon"}', id: "1" },
      { event: "done", data: "{}" },
    ])
  })
})

describe("createBackendGateway", () => {
  it("opens one remote conversation, streams the answer with its sources, and keeps the stored id", async () => {
    const calls: string[] = []
    const sse = [
      'event:sources\ndata: {"sources":[{"number":1,"sourceId":"local:a","title":"Fraude","locator":"Méthode","url":null}]}\n\n',
      'event:delta\ndata: {"text":"Voir [1]."}\n\n',
      'event:done\ndata: {"messageId":"m","outcome":"ANSWERED","sources":[]}\n\n',
    ].join("")
    const gateway = backend(sse, calls)

    const events = await collect(gateway.reply({ conversationId: "local-1", messages: [question] }, new AbortController().signal))
    await collect(gateway.reply({ conversationId: "local-1", messages: [question] }, new AbortController().signal))

    expect(events).toEqual([
      { type: "sources", sources: [{ number: 1, title: "Fraude", locator: "Méthode", url: null }] },
      { type: "text-delta", text: "Voir [1]." },
      { type: "stored", remoteId: "m" },
      { type: "done" },
    ])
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

  it("resumes a cut stream from the last event id, on the stream the backend named", async () => {
    const calls: { url: string; lastEventId?: string | null }[] = []
    const gateway = createBackendGateway({
      fetch: async (input, init) => {
        const url = String(input)
        calls.push({ url, lastEventId: new Headers(init?.headers).get("Last-Event-ID") })
        if (url.endsWith("/v1/conversations")) return Response.json({ id: "remote-4" }, { status: 201 })
        if (url.includes("/v1/streams/")) {
          return new Response(stream('id:2\nevent:delta\ndata: {"text":" suite"}\n\nid:3\nevent:done\ndata: {"messageId":"m4"}\n\n'))
        }
        // Cut after the first event, with no final event.
        return new Response(stream('id:1\nevent:delta\ndata: {"text":"Début"}\n\n'), { headers: { "X-Griote-Stream": "s-1" } })
      },
    })

    const events = await collect(gateway.reply({ conversationId: "local-4", messages: [question] }, new AbortController().signal))

    expect(events).toEqual([
      { type: "text-delta", text: "Début" },
      { type: "text-delta", text: " suite" },
      { type: "stored", remoteId: "m4" },
      { type: "done" },
    ])
    expect(calls.at(-1)).toEqual({ url: "/api/griote/v1/streams/s-1", lastEventId: "1" })
  })

  it("sends a rating for a stored answer of the conversation", async () => {
    const calls: { url: string; method?: string; body?: string }[] = []
    const remoteIds = new Map([["local-5", "remote-5"]])
    const gateway = createBackendGateway({
      remoteIds,
      fetch: async (input, init) => {
        calls.push({ url: String(input), method: init?.method, body: String(init?.body) })
        return new Response(null, { status: 204 })
      },
    })

    await gateway.rate?.({ conversationId: "local-5", remoteId: "m5", feedback: "down" })

    expect(calls).toEqual([{ url: "/api/griote/v1/conversations/remote-5/messages/m5/feedback", method: "PUT", body: '{"rating":"down"}' }])
  })
})
