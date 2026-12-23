"use client"

import Link from "next/link"
import { usePathname } from "next/navigation"
import { memo, useMemo } from "react"

import { isStreaming, type Conversation } from "@/core/conversation/conversation"
import { selectConversations } from "@/core/conversation/conversation-state"
import { useConversationState } from "@/features/conversations/conversations-provider"
import { cn } from "@/lib/utils"

import { groupByRecency } from "./group-by-recency"

interface HistoryListProps {
  onNavigate?: () => void
}

/** Reads the URL to mark the open conversation: render it under a Suspense boundary. */
export function HistoryList({ onNavigate }: HistoryListProps) {
  const pathname = usePathname()
  return <HistoryGroups activePath={pathname} onNavigate={onNavigate} />
}

/** The same list without the active item, for the prerendered shell. */
export function HistoryListFallback({ onNavigate }: HistoryListProps) {
  return <HistoryGroups activePath={null} onNavigate={onNavigate} />
}

function HistoryGroups({ activePath, onNavigate }: { activePath: string | null; onNavigate?: () => void }) {
  const state = useConversationState()
  const groups = useMemo(() => {
    const conversations = selectConversations(state)
    return conversations.length === 0 ? [] : groupByRecency(conversations, new Date())
  }, [state])

  if (!state.loaded) return null

  return (
    <nav aria-label="Historique des conversations">
      <h2 className="px-3 pb-1 text-xs font-medium text-subtle-foreground">Historique</h2>
      {groups.length === 0 ? (
        <p className="px-3 py-2 text-[0.8125rem] leading-relaxed text-muted-foreground">
          Vos conversations apparaîtront ici. Elles restent sur cet appareil.
        </p>
      ) : (
        groups.map((group) => (
          <section key={group.label} className="mt-3 first-of-type:mt-1">
            <h3 className="px-3 pb-1 text-[0.6875rem] font-medium tracking-wide text-subtle-foreground uppercase">{group.label}</h3>
            <ul className="flex flex-col gap-px">
              {group.conversations.map((conversation) => (
                <HistoryItem
                  key={conversation.id}
                  conversation={conversation}
                  active={activePath === `/c/${conversation.id}`}
                  onNavigate={onNavigate}
                />
              ))}
            </ul>
          </section>
        ))
      )}
    </nav>
  )
}

interface HistoryItemProps {
  conversation: Conversation
  active: boolean
  onNavigate?: () => void
}

const HistoryItem = memo(function HistoryItem({ conversation, active, onNavigate }: HistoryItemProps) {
  const streaming = isStreaming(conversation)
  return (
    <li>
      <Link
        href={`/c/${conversation.id}`}
        onClick={onNavigate}
        aria-current={active ? "page" : undefined}
        title={conversation.title}
        className={cn(
          "flex h-11 items-center gap-2 rounded-lg px-3 text-sm text-foreground/80 transition-colors select-none hover:bg-sidebar-accent hover:text-foreground md:h-8 md:text-[0.8125rem]",
          active && "bg-sidebar-accent text-foreground",
        )}
      >
        <span className="min-w-0 flex-1 truncate">{conversation.title}</span>
        {streaming && <span className="size-1.5 shrink-0 animate-pulse rounded-full bg-brand" role="status" aria-label="Réponse en cours" />}
      </Link>
    </li>
  )
})
