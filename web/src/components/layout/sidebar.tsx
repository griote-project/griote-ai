"use client"

import { ArrowUpRight, PanelLeftClose, SquarePen, X } from "lucide-react"
import Link from "next/link"
import { Suspense } from "react"

import { GrioteLogo } from "@/components/brand/griote-logo"
import { Button } from "@/components/ui/button"
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip"
import { GRIOTE_AI, GRIOTE_PROJECT } from "@/config/site"
import { HistoryList, HistoryListFallback } from "@/features/history/history-list"

import { ThemeMenu } from "./theme-menu"
import { AccountPanel } from "@/features/account/account-panel"

interface SidebarProps {
  onCollapse: () => void
  /** Called after a link is followed, so the phone drawer can close itself. */
  onNavigate?: () => void
  /** In the phone drawer the button closes the drawer, and no tooltip pops up on the first focus. */
  inDrawer?: boolean
}

export function Sidebar({ onCollapse, onNavigate, inDrawer = false }: SidebarProps) {
  return (
    <div className="flex h-full flex-col pt-safe pb-safe text-sidebar-foreground">
      <div className="flex h-14 shrink-0 items-center justify-between px-3.5">
        <GrioteLogo className="h-11 px-1 md:h-9" />
        {inDrawer ? (
          <Button variant="ghost" size="icon-lg" onClick={onCollapse} aria-label="Fermer le menu" className="size-11 text-muted-foreground hover:bg-sidebar-accent">
            <X className="size-5" />
          </Button>
        ) : (
          <Tooltip>
            <TooltipTrigger asChild>
              <Button variant="ghost" size="icon-sm" onClick={onCollapse} aria-label="Masquer la barre latérale" className="text-muted-foreground hover:bg-sidebar-accent">
                <PanelLeftClose />
              </Button>
            </TooltipTrigger>
            <TooltipContent side="right">Masquer la barre latérale</TooltipContent>
          </Tooltip>
        )}
      </div>

      <div className="px-3 pt-1">
        <Link
          href="/"
          onClick={onNavigate}
          className="flex h-11 items-center gap-2.5 rounded-lg border border-border-strong/70 bg-background px-3 text-sm font-medium transition-colors select-none hover:border-border-strong hover:bg-card active:bg-card md:h-9"
        >
          <SquarePen className="size-4 text-brand-ink" aria-hidden />
          Nouvelle conversation
        </Link>
      </div>

      <div className="mt-5 min-h-0 flex-1 overflow-y-auto overscroll-contain px-3 pb-4 [scrollbar-width:thin]">
        <Suspense fallback={<HistoryListFallback onNavigate={onNavigate} />}>
          <HistoryList onNavigate={onNavigate} />
        </Suspense>
      </div>

      <div className="border-t border-sidebar-border p-3">
        <AccountPanel />
        <p className="mb-2 flex items-center gap-2 px-1 text-xs text-muted-foreground">
          <span className="relative flex size-2" aria-hidden>
            <span className="absolute inline-flex size-full animate-ping rounded-full bg-brand/50 motion-reduce:hidden" />
            <span className="relative inline-flex size-2 rounded-full bg-brand" />
          </span>
          {GRIOTE_AI.name} · {GRIOTE_AI.status.toLowerCase()}
        </p>
        <div className="flex items-center gap-1">
          <a
            href={GRIOTE_PROJECT.url}
            target="_blank"
            rel="noreferrer"
            className="flex h-11 min-w-0 flex-1 items-center gap-2 rounded-lg px-2 text-sm text-foreground/85 transition-colors hover:bg-sidebar-accent hover:text-foreground md:h-9"
          >
            <span className="truncate">{GRIOTE_PROJECT.host}</span>
            <ArrowUpRight className="size-3.5 shrink-0 text-subtle-foreground" aria-hidden />
          </a>
          <ThemeMenu />
        </div>
      </div>
    </div>
  )
}
