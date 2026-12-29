import { ArrowUpRight } from "lucide-react"

import { GrioteMark } from "@/components/brand/griote-mark"
import { GRIOTE_PROJECT } from "@/config/site"
import type { RelatedLink } from "@/core/conversation/conversation"

export function RelatedLinks({ links }: { links: readonly RelatedLink[] }) {
  if (links.length === 0) return null
  return (
    <section aria-label="Liens utiles" className="mt-6 animate-message-in">
      <h3 className="text-xs font-medium tracking-wide text-subtle-foreground uppercase">Sur {GRIOTE_PROJECT.host}</h3>
      <ul className="mt-2 grid gap-2 sm:grid-cols-3">
        {links.map((link) => (
          <li key={link.href}>
            <a
              href={link.href}
              target="_blank"
              rel="noreferrer"
              className="group flex h-full min-h-16 items-start gap-3 rounded-xl border bg-card p-3 transition-colors select-none hover:border-border-strong active:bg-surface"
            >
              <span className="mt-0.5 grid size-7 shrink-0 place-items-center rounded-md bg-brand-soft">
                <GrioteMark className="size-4" />
              </span>
              <span className="min-w-0 flex-1">
                {/* Inline arrow: it follows the last word when the label wraps */}
                <span className="block text-sm font-medium text-pretty">
                  {link.label}
                  <ArrowUpRight
                    className="ml-1 inline-block size-3.5 align-[-0.15em] text-subtle-foreground transition-transform group-hover:translate-x-0.5 group-hover:-translate-y-0.5"
                    aria-hidden
                  />
                </span>
                <span className="mt-0.5 block text-xs leading-snug text-muted-foreground">{link.description}</span>
              </span>
            </a>
          </li>
        ))}
      </ul>
    </section>
  )
}
