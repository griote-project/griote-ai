"use client"

import { Menu, PanelLeftOpen, SquarePen } from "lucide-react"
import Link from "next/link"

import { GrioteMark } from "@/components/brand/griote-mark"
import { Button } from "@/components/ui/button"
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip"
import { cn } from "@/lib/utils"

import { useShell } from "./shell-context"

interface TopBarProps {
  children?: React.ReactNode
  actions?: React.ReactNode
  className?: string
}

/**
 * On phones: menu on the left, new conversation on the right, both within thumb reach and
 * 44px tall. On wider screens the sidebar holds these, and only reopening it is offered here.
 */
export function TopBar({ children, actions, className }: TopBarProps) {
  const { sidebarOpen, toggleSidebar, openMobileNav } = useShell()

  return (
    <header className={cn("shrink-0 pt-safe", className)}>
      <div className="flex h-14 items-center gap-1 px-2 md:gap-2 md:px-4">
        <Button variant="ghost" onClick={openMobileNav} aria-label="Ouvrir le menu" className="size-11 text-muted-foreground md:hidden">
          <Menu className="size-5" />
        </Button>
        {!sidebarOpen && (
          <div className="hidden items-center gap-1 md:flex">
            <Tooltip>
              <TooltipTrigger asChild>
                <Button variant="ghost" size="icon" onClick={toggleSidebar} aria-label="Afficher la barre latérale" className="text-muted-foreground">
                  <PanelLeftOpen />
                </Button>
              </TooltipTrigger>
              <TooltipContent side="right">Afficher la barre latérale</TooltipContent>
            </Tooltip>
            <GrioteMark className="mr-1 size-6" />
          </div>
        )}
        <div className="flex min-w-0 flex-1 items-center">{children}</div>
        {actions && <div className="flex shrink-0 items-center gap-1">{actions}</div>}
        <Button asChild variant="ghost" className="size-11 text-muted-foreground md:hidden">
          <Link href="/" aria-label="Nouvelle conversation">
            <SquarePen className="size-5" />
          </Link>
        </Button>
      </div>
    </header>
  )
}
