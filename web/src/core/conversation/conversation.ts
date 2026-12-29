/** A link the assistant offers next to an answer. */
export interface RelatedLink {
  label: string
  description: string
  href: string
}

/** A work of the corpus an answer cites as [number]. */
export interface SourceCitation {
  number: number
  title: string
  locator: string | null
  url: string | null
}

export type Feedback = "up" | "down"

export type AssistantStatus = "streaming" | "done" | "stopped" | "failed"

export interface UserMessage {
  readonly id: string
  readonly role: "user"
  readonly content: string
  readonly createdAt: string
}

export interface AssistantMessage {
  readonly id: string
  readonly role: "assistant"
  /** Markdown. */
  readonly content: string
  readonly links: readonly RelatedLink[]
  readonly sources?: readonly SourceCitation[]
  /** The id the assistant's service gave this answer: what feedback refers to. */
  readonly remoteId?: string
  readonly feedback?: Feedback
  readonly status: AssistantStatus
  readonly createdAt: string
}

export type Message = UserMessage | AssistantMessage

export interface Conversation {
  readonly id: string
  readonly title: string
  readonly createdAt: string
  readonly updatedAt: string
  readonly messages: readonly Message[]
}

/** Where ids and time come from: injected, so the domain stays deterministic under test. */
export interface DomainContext {
  newId: () => string
  now: () => Date
}

const TITLE_LENGTH = 56

export function deriveTitle(content: string): string {
  const clean = content.replace(/\s+/g, " ").trim()
  if (!clean) return "Nouvelle conversation"
  return clean.length > TITLE_LENGTH ? `${clean.slice(0, TITLE_LENGTH - 3).trimEnd()}…` : clean
}

export function createUserMessage(content: string, context: DomainContext): UserMessage {
  return { id: context.newId(), role: "user", content: content.trim(), createdAt: context.now().toISOString() }
}

export function createAssistantMessage(context: DomainContext): AssistantMessage {
  return {
    id: context.newId(),
    role: "assistant",
    content: "",
    links: [],
    status: "streaming",
    createdAt: context.now().toISOString(),
  }
}

export function createConversation(firstMessage: UserMessage, context: DomainContext): Conversation {
  return {
    id: context.newId(),
    title: deriveTitle(firstMessage.content),
    createdAt: firstMessage.createdAt,
    updatedAt: firstMessage.createdAt,
    messages: [firstMessage],
  }
}

export function isStreaming(conversation: Conversation | undefined): boolean {
  const last = conversation?.messages.at(-1)
  return last?.role === "assistant" && last.status === "streaming"
}
