import { describe, expect, it } from "vitest"

import type { Conversation } from "@/core/conversation/conversation"

import { groupByRecency } from "./group-by-recency"

function at(id: string, updatedAt: Date): Conversation {
  const iso = updatedAt.toISOString()
  return { id, title: id, createdAt: iso, updatedAt: iso, messages: [] }
}

describe("groupByRecency", () => {
  const now = new Date(2026, 5, 15, 14, 0)
  const daysAgo = (days: number) => new Date(2026, 5, 15 - days, 9, 0)

  it("splits conversations into today, last 7 days and older", () => {
    const groups = groupByRecency([at("today", daysAgo(0)), at("week", daysAgo(3)), at("old", daysAgo(30))], now)
    expect(groups.map((group) => [group.label, group.conversations.map((c) => c.id)])).toEqual([
      ["Aujourd'hui", ["today"]],
      ["7 derniers jours", ["week"]],
      ["Plus ancien", ["old"]],
    ])
  })

  it("leaves out empty groups", () => {
    expect(groupByRecency([at("old", daysAgo(30))], now).map((group) => group.label)).toEqual(["Plus ancien"])
    expect(groupByRecency([], now)).toEqual([])
  })
})
