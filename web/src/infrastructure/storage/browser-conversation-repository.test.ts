import { describe, expect, it } from "vitest"

import type { Conversation } from "@/core/conversation/conversation"

import { createBrowserConversationRepository } from "./browser-conversation-repository"

function fakeStorage(initial: Record<string, string> = {}) {
  const data = new Map(Object.entries(initial))
  return {
    data,
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => void data.set(key, value),
  }
}

function conversation(id: string): Conversation {
  return { id, title: id, createdAt: "2026-01-01T00:00:00Z", updatedAt: "2026-01-01T00:00:00Z", messages: [] }
}

describe("browser conversation repository", () => {
  it("saves and loads conversations", async () => {
    const repository = createBrowserConversationRepository(fakeStorage())
    await repository.save([conversation("a"), conversation("b")])
    expect((await repository.load()).map((c) => c.id)).toEqual(["a", "b"])
  })

  it("keeps only the most recent conversations", async () => {
    const storage = fakeStorage()
    const repository = createBrowserConversationRepository(storage, { limit: 1 })
    await repository.save([conversation("a"), conversation("b")])
    expect((await repository.load()).map((c) => c.id)).toEqual(["a"])
  })

  it("returns nothing for missing, corrupt or older data", async () => {
    expect(await createBrowserConversationRepository(fakeStorage()).load()).toEqual([])
    expect(await createBrowserConversationRepository(fakeStorage({ "griote-ai:conversations": "{not json" })).load()).toEqual([])
    const older = JSON.stringify([conversation("a")])
    expect(await createBrowserConversationRepository(fakeStorage({ "griote-ai:conversations": older })).load()).toEqual([])
  })

  it("drops entries that are not conversations", async () => {
    const payload = JSON.stringify({ version: 1, conversations: [conversation("a"), { id: 3 }, null] })
    const repository = createBrowserConversationRepository(fakeStorage({ "griote-ai:conversations": payload }))
    expect((await repository.load()).map((c) => c.id)).toEqual(["a"])
  })

  it("does not throw when storage is full", async () => {
    const repository = createBrowserConversationRepository({
      getItem: () => null,
      setItem: () => {
        throw new Error("QuotaExceededError")
      },
    })
    await expect(repository.save([conversation("a")])).resolves.toBeUndefined()
  })
})
