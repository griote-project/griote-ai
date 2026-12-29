"use client"

import { ArrowDown } from "lucide-react"
import Link from "next/link"
import { useCallback, useState } from "react"

import { Button } from "@/components/ui/button"
import { isStreaming, type Conversation } from "@/core/conversation/conversation"
import { Composer } from "@/features/chat/composer"
import { DemoNotice } from "@/features/chat/demo-notice"
import { useConversationActions, useConversationState } from "@/features/conversations/conversations-provider"
import { useStickToBottom } from "@/hooks/use-stick-to-bottom"

import { AssistantMessage } from "./assistant-message"
import { ConversationHeader } from "./conversation-header"
import { UserMessage } from "./user-message"

export function ConversationView({ id }: { id: string }) {
  const state = useConversationState()
  const conversation = state.byId[id]
  if (!conversation) return state.loaded ? <ConversationNotFound /> : <div className="h-full" aria-busy />
  return <ConversationThread conversation={conversation} />
}

function ConversationThread({ conversation }: { conversation: Conversation }) {
  const { id } = conversation
  const { send, stop, regenerate, rate } = useConversationActions()
  const streaming = isStreaming(conversation)
  const [value, setValue] = useState("")
  const { scrollRef, contentRef, atBottom, scrollToBottom } = useStickToBottom<HTMLDivElement, HTMLDivElement>()

  const handleSubmit = useCallback(
    (content: string) => {
      send(id, content)
      requestAnimationFrame(() => scrollToBottom())
    },
    [id, send, scrollToBottom],
  )

  return (
    <div className="flex h-full min-h-0 flex-col">
      <ConversationHeader conversation={conversation} />

      <div ref={scrollRef} className="min-h-0 flex-1 overflow-y-auto overscroll-contain">
        <div ref={contentRef} className="mx-auto flex w-full max-w-[46rem] flex-col gap-7 px-4 pt-6 pb-10 sm:px-6">
          {conversation.messages.map((message, index) =>
            message.role === "user" ? (
              <div key={message.id} className={index > 0 ? "mt-6" : undefined}>
                <UserMessage message={message} />
              </div>
            ) : (
              <AssistantMessage
                key={message.id}
                message={message}
                onRate={rate ? (feedback) => rate(id, message.id, feedback) : undefined}
                onRegenerate={index === conversation.messages.length - 1 && !streaming ? () => regenerate(id) : undefined}
              />
            ),
          )}
        </div>
      </div>

      <div className="relative shrink-0 px-3 pb-safe-3 sm:px-6">
        {!atBottom && (
          <Button
            variant="outline"
            onClick={() => scrollToBottom()}
            aria-label="Revenir à la fin de la conversation"
            className="absolute -top-14 left-1/2 size-10 -translate-x-1/2 rounded-full bg-card shadow-composer animate-in fade-in-0 zoom-in-95"
          >
            <ArrowDown />
          </Button>
        )}
        <div className="mx-auto w-full max-w-[46rem]">
          <Composer
            value={value}
            onValueChange={setValue}
            onSubmit={handleSubmit}
            streaming={streaming}
            onStop={() => stop(id)}
            placeholder="Posez une autre question…"
          />
          <DemoNotice className="mt-2" />
        </div>
      </div>
    </div>
  )
}

function ConversationNotFound() {
  return (
    <div className="grid h-full place-items-center px-6 text-center">
      <div className="max-w-sm">
        <h1 className="font-serif text-2xl">Conversation introuvable</h1>
        <p className="mt-2 text-sm text-muted-foreground">
          Elle a peut-être été supprimée, ou elle a été commencée sur un autre appareil : l&apos;historique reste sur
          l&apos;appareil où il a été créé.
        </p>
        <Button asChild className="mt-5 h-11 px-5">
          <Link href="/">Nouvelle conversation</Link>
        </Button>
      </div>
    </div>
  )
}
