"use client"

import { GRIOTE_AI } from "@/config/site"
import { cn } from "@/lib/utils"
import { useServices } from "@/services/services-provider"

export function DemoNotice({ className }: { className?: string }) {
  const { assistantMode } = useServices()
  return (
    <p className={cn("text-center text-xs leading-relaxed text-subtle-foreground", className)}>
      {assistantMode === "backend"
        ? `${GRIOTE_AI.name} est en cours de développement et peut se tromper. Vérifiez les sources citées.`
        : `${GRIOTE_AI.name} est en cours de développement. Pour l'instant, il présente le projet Griote.`}
    </p>
  )
}
