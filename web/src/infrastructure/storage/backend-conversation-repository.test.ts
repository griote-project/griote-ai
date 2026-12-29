import { describe, expect, it } from "vitest"

import { createBackendConversationRepository } from "./backend-conversation-repository"

describe("createBackendConversationRepository", () => {
  it("loads the backend's conversations with their threads and remembers their ids", async () => {
    const remoteIds = new Map<string, string>()
    const repository = createBackendConversationRepository({
      remoteIds,
      fetch: async (input) => {
        const url = String(input)
        if (url.includes("?limit=")) {
          return Response.json([{ id: "c1", title: "Fraude", createdAt: "2026-12-29T10:00:00Z", updatedAt: "2026-12-29T10:01:00Z" }])
        }
        return Response.json({
          conversation: { id: "c1" },
          messages: [
            { id: "u1", role: "user", content: "Question", createdAt: "2026-12-29T10:00:00Z" },
            { id: "a1", role: "assistant", content: "Réponse [1].", createdAt: "2026-12-29T10:01:00Z" },
          ],
        })
      },
    })

    const [conversation] = await repository.load()

    expect(conversation?.messages).toEqual([
      { id: "u1", role: "user", content: "Question", createdAt: "2026-12-29T10:00:00Z" },
      { id: "a1", role: "assistant", content: "Réponse [1].", links: [], remoteId: "a1", status: "done", createdAt: "2026-12-29T10:01:00Z" },
    ])
    expect(remoteIds.get("c1")).toBe("c1")
  })

  it("loads nothing when signed out, instead of failing", async () => {
    const repository = createBackendConversationRepository({
      remoteIds: new Map(),
      fetch: async () => Response.json({ detail: "Connectez-vous" }, { status: 401 }),
    })
    await expect(repository.load()).resolves.toEqual([])
  })
})
