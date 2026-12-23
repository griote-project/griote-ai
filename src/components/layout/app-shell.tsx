"use client"

import { useCallback, useMemo, useState } from "react"

import { Sheet, SheetContent, SheetDescription, SheetTitle } from "@/components/ui/sheet"
import { ConversationsProvider } from "@/features/conversations/conversations-provider"
import { cn } from "@/lib/utils"
import { ServicesProvider } from "@/services/services-provider"

import { ShellContext, type ShellContextValue } from "./shell-context"
import { Sidebar } from "./sidebar"

export function AppShell({ children }: { children: React.ReactNode }) {
  const [sidebarOpen, setSidebarOpen] = useState(true)
  const [mobileNavOpen, setMobileNavOpen] = useState(false)

  const toggleSidebar = useCallback(() => setSidebarOpen((open) => !open), [])
  const openMobileNav = useCallback(() => setMobileNavOpen(true), [])
  const closeMobileNav = useCallback(() => setMobileNavOpen(false), [])

  const shell = useMemo<ShellContextValue>(
    () => ({ sidebarOpen, toggleSidebar, openMobileNav }),
    [sidebarOpen, toggleSidebar, openMobileNav],
  )

  return (
    <ServicesProvider>
    <ConversationsProvider>
      <ShellContext value={shell}>
        <div className="flex h-dvh overflow-hidden">
          <aside
            aria-label="Navigation principale"
            className={cn(
              "hidden w-68 shrink-0 border-r border-sidebar-border bg-sidebar transition-[margin] duration-300 ease-out-expo md:block",
              !sidebarOpen && "-ml-68",
            )}
            inert={!sidebarOpen}
          >
            <Sidebar onCollapse={toggleSidebar} />
          </aside>

          <Sheet open={mobileNavOpen} onOpenChange={setMobileNavOpen}>
            <SheetContent side="left" showCloseButton={false} className="w-[86vw] max-w-80 gap-0 border-sidebar-border bg-sidebar p-0 md:hidden">
              <SheetTitle className="sr-only">Navigation</SheetTitle>
              <SheetDescription className="sr-only">Nouvelle conversation, historique et réglages</SheetDescription>
              <Sidebar inDrawer onNavigate={closeMobileNav} onCollapse={closeMobileNav} />
            </SheetContent>
          </Sheet>

          <main className="relative flex min-w-0 flex-1 flex-col">{children}</main>
        </div>
      </ShellContext>
    </ConversationsProvider>
    </ServicesProvider>
  )
}
