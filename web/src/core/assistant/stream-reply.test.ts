import { describe, expect, it } from "vitest"

import type { ConversationAction } from "@/core/conversation/conversation-state"

import type { AssistantEvent, AssistantGateway } from "./assistant-gateway"
import { streamReply } from "./stream-reply"

const request = { conversationId: "c1", messages: [] }
const now = () => new Date("2026-01-01T00:00:00Z")

function gatewayOf(run: (signal: AbortSignal) => AsyncGenerator<AssistantEvent>): AssistantGateway {
  return { reply: (_request, signal) => run(signal) }
}

async function collect(gateway: AssistantGateway, controller = new AbortController()) {
  const actions: ConversationAction[] = []
  await streamReply({ gateway, request, messageId: "m1", signal: controller.signal, dispatch: (a) => actions.push(a), now })
  return actions
}

const statusOf = (actions: ConversationAction[]) =>
  actions.flatMap((action) => (action.type === "assistant/status-changed" ? [action.status] : []))

describe("streamReply", () => {
  it("turns gateway events into actions and finishes once", async () => {
    const actions = await collect(
      gatewayOf(async function* () {
        yield { type: "text-delta", text: "Bonjour" }
        yield { type: "links", links: [] }
        yield { type: "done" }
      }),
    )
    expect(actions.map((action) => action.type)).toEqual([
      "assistant/text-appended",
      "assistant/links-received",
      "assistant/status-changed",
    ])
    expect(statusOf(actions)).toEqual(["done"])
  })

  it("marks the reply stopped when aborted", async () => {
    const controller = new AbortController()
    const actions = await collect(
      gatewayOf(async function* () {
        yield { type: "text-delta", text: "Début" }
        controller.abort()
        yield { type: "text-delta", text: "jamais affiché" }
      }),
      controller,
    )
    expect(actions.filter((action) => action.type === "assistant/text-appended")).toHaveLength(1)
    expect(statusOf(actions)).toEqual(["stopped"])
  })

  it("marks the reply stopped when the gateway throws because of the abort", async () => {
    const controller = new AbortController()
    const actions = await collect(
      gatewayOf(async function* (signal) {
        controller.abort()
        throw signal.reason
      }),
      controller,
    )
    expect(statusOf(actions)).toEqual(["stopped"])
  })

  it("marks the reply failed when the gateway throws", async () => {
    const actions = await collect(
      gatewayOf(async function* () {
        yield { type: "text-delta", text: "Début" }
        throw new Error("network")
      }),
    )
    expect(statusOf(actions)).toEqual(["failed"])
  })

  it("finishes as done when the stream ends without a done event", async () => {
    const actions = await collect(gatewayOf(async function* () {}))
    expect(statusOf(actions)).toEqual(["done"])
  })
})
