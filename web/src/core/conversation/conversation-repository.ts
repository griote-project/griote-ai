import type { Conversation } from "./conversation"

/**
 * Where conversations are kept between visits. Today the browser, tomorrow the Griote API:
 * the screens only know this contract.
 */
export interface ConversationRepository {
  load(): Promise<Conversation[]>
  save(conversations: readonly Conversation[]): Promise<void>
  /** For a store that keeps each conversation on its own; others forget it at the next save. */
  remove?(conversationId: string): Promise<void>
}
