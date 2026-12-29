import { ArrowUpRight } from "lucide-react"

import type { Suggestion } from "./suggestions"

interface SuggestionListProps {
  suggestions: readonly Suggestion[]
  onPick: (prompt: string) => void
}

export function SuggestionList({ suggestions, onPick }: SuggestionListProps) {
  return (
    <section aria-labelledby="suggestions-title">
      <h2 id="suggestions-title" className="px-1 text-xs font-medium tracking-wide text-subtle-foreground uppercase">
        Par exemple
      </h2>
      <ul className="mt-2 border-t">
        {suggestions.map((suggestion) => (
          <li key={suggestion.prompt} className="border-b">
            <button
              type="button"
              onClick={() => onPick(suggestion.prompt)}
              className="group flex min-h-14 w-full items-center gap-4 px-1 py-3 text-left transition-colors select-none hover:bg-surface/70 active:bg-surface"
            >
              <span className="hidden w-44 shrink-0 text-xs text-muted-foreground sm:block">{suggestion.field}</span>
              <span className="min-w-0 flex-1">
                <span className="mb-0.5 block text-xs text-muted-foreground sm:hidden">{suggestion.field}</span>
                <span className="block font-serif text-[1.0625rem] leading-snug text-foreground/90 group-hover:text-foreground">
                  {suggestion.prompt}
                </span>
              </span>
              <ArrowUpRight
                className="size-4 shrink-0 text-subtle-foreground transition-[color,transform] duration-200 group-hover:translate-x-0.5 group-hover:-translate-y-0.5 group-hover:text-brand-ink"
                aria-hidden
              />
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}
