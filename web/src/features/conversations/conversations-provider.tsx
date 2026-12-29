"use client"

import { createContext, use, useCallback, useEffect, useMemo, useReducer, useRef } from "react"

import { streamReply } from "@/core/assistant/stream-reply"
import { createAssistantMessage, createConversation, createUserMessage, type Feedback, type Message } from "@/core/conversation/conversation"
import {
  conversationReducer,
  initialConversationState,
  selectConversations,
  selectHasActiveReply,
  type ConversationState,
} from "@/core/conversation/conversation-state"
import { useServices } from "@/services/services-provider"

export interface ConversationActions {
  /** Creates a conversation from a first question, starts the answer, returns the new id. */
  start: (content: string) => string
  send: (conversationId: string, content: string) => void
  stop: (conversationId: string) => void
  remove: (conversationId: string) => void
  /** Asks the last question again, in place of its answer. */
  regenerate: (conversationId: string) => void
  /** Present only when the assistant records ratings. */
  rate?: (conversationId: string, messageId: string, feedback: Feedback) => void
}

const StateContext = createContext<ConversationState | null>(null)
const ActionsContext = createContext<ConversationActions | null>(null)

export function ConversationsProvider({ children }: { children: React.ReactNode }) {
  const services = useServices()
  const [state, dispatch] = useReducer(conversationReducer, initialConversationState)
  const controllers = useRef(new Map<string, AbortController>())
  const stateRef = useRef(state)

  useEffect(() => {
    stateRef.current = state
  }, [state])

  useEffect(() => {
    let cancelled = false
    void services.conversations.load().then((conversations) => {
      if (!cancelled) dispatch({ type: "conversations/loaded", conversations })
    })
    return () => {
      cancelled = true
    }
  }, [services])

  // Saved once an answer is complete, not on every streamed word.
  const hasActiveReply = selectHasActiveReply(state)
  useEffect(() => {
    if (!state.loaded || hasActiveReply) return
    void services.conversations.save(selectConversations(state))
  }, [state, hasActiveReply, services])

  useEffect(() => {
    const running = controllers.current
    return () => running.forEach((controller) => controller.abort())
  }, [])

  const reply = useCallback(
    (conversationId: string, thread: readonly Message[]) => {
      const answer = createAssistantMessage(services)
      dispatch({ type: "message/appended", conversationId, message: answer })

      controllers.current.get(conversationId)?.abort()
      const controller = new AbortController()
      controllers.current.set(conversationId, controller)

      void streamReply({
        gateway: services.assistant,
        request: { conversationId, messages: thread },
        messageId: answer.id,
        signal: controller.signal,
        dispatch,
        now: services.now,
      }).finally(() => {
        if (controllers.current.get(conversationId) === controller) controllers.current.delete(conversationId)
      })
    },
    [services],
  )

  const actions = useMemo<ConversationActions>(
    () => ({
      start: (content) => {
        const question = createUserMessage(content, services)
        const conversation = createConversation(question, services)
        dispatch({ type: "conversation/created", conversation })
        reply(conversation.id, conversation.messages)
        return conversation.id
      },
      send: (conversationId, content) => {
        const conversation = stateRef.current.byId[conversationId]
        if (!conversation) return
        const question = createUserMessage(content, services)
        dispatch({ type: "message/appended", conversationId, message: question })
        reply(conversationId, [...conversation.messages, question])
      },
      stop: (conversationId) => controllers.current.get(conversationId)?.abort(),
      remove: (conversationId) => {
        controllers.current.get(conversationId)?.abort()
        dispatch({ type: "conversation/deleted", conversationId })
        void services.conversations.remove?.(conversationId).catch(() => undefined)
      },
      regenerate: (conversationId) => {
        const conversation = stateRef.current.byId[conversationId]
        const last = conversation?.messages.at(-1)
        if (!conversation || last?.role !== "assistant" || last.status === "streaming") return
        dispatch({ type: "message/removed", conversationId, messageId: last.id })
        reply(conversationId, conversation.messages.slice(0, -1))
      },
      rate: services.assistant.rate
        ? (conversationId, messageId, feedback) => {
            const message = stateRef.current.byId[conversationId]?.messages.find((candidate) => candidate.id === messageId)
            if (message?.role !== "assistant" || !message.remoteId) return
            const previous = message.feedback
            dispatch({ type: "assistant/rated", conversationId, messageId, feedback })
            void services.assistant.rate?.({ conversationId, remoteId: message.remoteId, feedback }).catch(() => {
              // Not recorded: the thumb goes back, so the screen never claims what the service did not keep.
              dispatch({ type: "assistant/rated", conversationId, messageId, feedback: previous ?? null })
            })
          }
        : undefined,
    }),
    [reply, services],
  )

  return (
    <ActionsContext value={actions}>
      <StateContext value={state}>{children}</StateContext>
    </ActionsContext>
  )
}

export function useConversationState(): ConversationState {
  const value = use(StateContext)
  if (!value) throw new Error("useConversationState must be used inside ConversationsProvider")
  return value
}

export function useConversationActions(): ConversationActions {
  const value = use(ActionsContext)
  if (!value) throw new Error("useConversationActions must be used inside ConversationsProvider")
  return value
}
