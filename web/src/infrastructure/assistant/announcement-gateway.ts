import type { AssistantEvent, AssistantGateway, AssistantRequest } from "@/core/assistant/assistant-gateway"
import type { RelatedLink, UserMessage } from "@/core/conversation/conversation"

import { ANNOUNCEMENT_LINKS, buildAnnouncement } from "./announcement-content"
import { chunkText, sleep as defaultSleep, type Sleep } from "./text-stream"

interface AnnouncementGatewayOptions {
  compose?: (question: string) => string
  links?: readonly RelatedLink[]
  /** Pause before the first words, as a model would take. */
  firstTokenDelayMs?: number
  chunkDelayMs?: number
  wordsPerChunk?: number
  sleep?: Sleep
}

/**
 * The assistant of this preview: whatever the question, it presents Griote Project and
 * announces Griote AI, streamed like a real answer. Replace it in `services/services.ts`.
 */
export function createAnnouncementGateway(options: AnnouncementGatewayOptions = {}): AssistantGateway {
  const {
    compose = buildAnnouncement,
    links = ANNOUNCEMENT_LINKS,
    firstTokenDelayMs = 700,
    chunkDelayMs = 30,
    wordsPerChunk = 3,
    sleep = defaultSleep,
  } = options

  return {
    async *reply(request: AssistantRequest, signal: AbortSignal): AsyncIterable<AssistantEvent> {
      const question = [...request.messages].reverse().find((message): message is UserMessage => message.role === "user")

      await sleep(firstTokenDelayMs, signal)
      for (const text of chunkText(compose(question?.content ?? ""), wordsPerChunk)) {
        yield { type: "text-delta", text }
        await sleep(chunkDelayMs, signal)
      }
      yield { type: "links", links }
      yield { type: "done" }
    },
  }
}
