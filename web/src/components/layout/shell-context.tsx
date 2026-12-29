"use client"

import { createContext, use } from "react"

export interface ShellContextValue {
  /** Whether the sidebar is shown on wide screens; on phones it is a drawer, see `openMobileNav`. */
  sidebarOpen: boolean
  toggleSidebar: () => void
  openMobileNav: () => void
}

export const ShellContext = createContext<ShellContextValue | null>(null)

export function useShell(): ShellContextValue {
  const value = use(ShellContext)
  if (!value) throw new Error("useShell must be used inside AppShell")
  return value
}
