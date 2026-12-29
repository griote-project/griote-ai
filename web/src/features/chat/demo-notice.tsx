import { GRIOTE_AI } from "@/config/site"
import { cn } from "@/lib/utils"

export function DemoNotice({ className }: { className?: string }) {
  return (
    <p className={cn("text-center text-xs leading-relaxed text-subtle-foreground", className)}>
      {GRIOTE_AI.name} est en cours de développement. Pour l&apos;instant, il présente le projet Griote.
    </p>
  )
}
