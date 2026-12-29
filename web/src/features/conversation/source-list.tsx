import { ArrowUpRight, FileText } from "lucide-react"

import type { SourceCitation } from "@/core/conversation/conversation"

/** The works the answer cites as [n], in the order of their numbers. */
export function SourceList({ sources }: { sources: readonly SourceCitation[] }) {
  if (sources.length === 0) return null
  return (
    <section aria-label="Sources citées" className="mt-6 animate-message-in">
      <h3 className="text-xs font-medium tracking-wide text-subtle-foreground uppercase">Sources</h3>
      <ol className="mt-2 grid gap-2 sm:grid-cols-2">
        {sources.map((source) => (
          <li key={source.number} id={`source-${source.number}`}>
            <SourceCard source={source} />
          </li>
        ))}
      </ol>
    </section>
  )
}

function SourceCard({ source }: { source: SourceCitation }) {
  const body = (
    <>
      <span
        className="grid size-7 shrink-0 place-items-center rounded-md border bg-surface text-xs font-semibold tabular-nums"
        aria-label={`Source ${source.number}`}
      >
        {source.number}
      </span>
      <span className="min-w-0 flex-1">
        <span className="block text-sm font-medium text-pretty">
          {source.title}
          {source.url && (
            <ArrowUpRight
              className="ml-1 inline-block size-3.5 align-[-0.15em] text-subtle-foreground transition-transform group-hover:translate-x-0.5 group-hover:-translate-y-0.5"
              aria-hidden
            />
          )}
        </span>
        {source.locator && (
          <span className="mt-0.5 flex items-center gap-1 text-xs leading-snug text-muted-foreground">
            <FileText className="size-3 shrink-0" aria-hidden />
            {source.locator}
          </span>
        )}
      </span>
    </>
  )
  const frame = "flex h-full min-h-16 items-start gap-3 rounded-xl border bg-card p-3"
  if (!source.url) return <div className={frame}>{body}</div>
  return (
    <a
      href={source.url}
      target="_blank"
      rel="noreferrer"
      className={`group ${frame} transition-colors select-none hover:border-border-strong active:bg-surface`}
    >
      {body}
    </a>
  )
}
