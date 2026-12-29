import type { DomainContext } from "@/core/conversation/conversation"

/** Ids and time that move forward predictably, one step per call. */
export function fakeContext(start = "2026-01-01T10:00:00.000Z"): DomainContext {
  let id = 0
  let time = new Date(start).getTime()
  return {
    newId: () => `id-${++id}`,
    now: () => new Date((time += 1000)),
  }
}
