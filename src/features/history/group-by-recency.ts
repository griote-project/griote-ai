import type { Conversation } from "@/core/conversation/conversation"

export interface HistoryGroup {
  label: string
  conversations: Conversation[]
}

const DAY = 24 * 60 * 60 * 1000

/** Splits conversations, already sorted newest first, into Aujourd'hui / 7 derniers jours / Plus ancien. */
export function groupByRecency(conversations: readonly Conversation[], now: Date): HistoryGroup[] {
  const startOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate()).getTime()
  const buckets: HistoryGroup[] = [
    { label: "Aujourd'hui", conversations: [] },
    { label: "7 derniers jours", conversations: [] },
    { label: "Plus ancien", conversations: [] },
  ]
  for (const conversation of conversations) {
    const time = new Date(conversation.updatedAt).getTime()
    const bucket = time >= startOfToday ? 0 : time >= startOfToday - 6 * DAY ? 1 : 2
    buckets[bucket].conversations.push(conversation)
  }
  return buckets.filter((group) => group.conversations.length > 0)
}
