"use client"

import { createContext, use, useState } from "react"

import { createServices, type Services } from "./services"

const ServicesContext = createContext<Services | null>(null)

interface ServicesProviderProps {
  children: React.ReactNode
  /** Tests and stories pass their own; the app uses the composition root. */
  services?: Services
}

export function ServicesProvider({ children, services }: ServicesProviderProps) {
  const [value] = useState(() => services ?? createServices())
  return <ServicesContext value={value}>{children}</ServicesContext>
}

export function useServices(): Services {
  const value = use(ServicesContext)
  if (!value) throw new Error("useServices must be used inside ServicesProvider")
  return value
}
