import { GrioteMark } from "@/components/brand/griote-mark"
import { GRIOTE_AI } from "@/config/site"
import type { AssistantMessage as AssistantMessageData, Feedback } from "@/core/conversation/conversation"

import { Markdown } from "./markdown"
import { MessageActions } from "./message-actions"
import { RelatedLinks } from "./related-links"
import { SourceList } from "./source-list"

interface AssistantMessageProps {
  message: AssistantMessageData
  onRate?: (feedback: Feedback) => void
  onRegenerate?: () => void
}

export function AssistantMessage({ message, onRate, onRegenerate }: AssistantMessageProps) {
  const streaming = message.status === "streaming"
  const hasText = message.content.length > 0

  return (
    <article aria-label={`Réponse de ${GRIOTE_AI.name}`} aria-busy={streaming} className="animate-message-in">
      <header className="mb-3 flex items-center gap-2">
        <GrioteMark speaking={streaming} className="size-5" />
        <span className="text-sm font-semibold">{GRIOTE_AI.name}</span>
        {streaming && !hasText && (
          <span className="text-sm text-muted-foreground" role="status">
            rédige sa réponse…
          </span>
        )}
      </header>

      {hasText && <Markdown content={message.content} />}

      {message.status === "stopped" && <p className="mt-3 text-sm text-muted-foreground italic">Réponse interrompue.</p>}
      {message.status === "failed" && (
        <p role="alert" className="mt-3 text-sm text-destructive">
          La réponse n&apos;a pas pu aboutir. Réessayez dans un instant.
        </p>
      )}

      {!streaming && message.sources && <SourceList sources={message.sources} />}

      {!streaming && <RelatedLinks links={message.links} />}

      {!streaming && (hasText || onRegenerate) && (
        <div className="mt-3 -ml-2 flex items-center sm:-ml-1.5">
          <MessageActions
            content={message.content}
            feedback={message.feedback}
            onRate={message.remoteId ? onRate : undefined}
            onRegenerate={onRegenerate}
          />
        </div>
      )}
    </article>
  )
}
