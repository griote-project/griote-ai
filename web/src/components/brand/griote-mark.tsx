import { cn } from "@/lib/utils"

import { BAR_WIDTH, MARK_BARS } from "./mark-bars"

interface GrioteMarkProps {
  className?: string
  /** The bars ripple like a voice: used while Griote AI is working on an answer. */
  speaking?: boolean
}

/** A capital G drawn only with vertical strokes: the voice of the griot, line after line. */
export function GrioteMark({ className, speaking = false }: GrioteMarkProps) {
  return (
    <svg viewBox="0 0 64 64" className={cn("shrink-0 fill-brand", speaking && "mark-wave", className)} aria-hidden>
      {MARK_BARS.map(([x, y, height], index) => (
        <rect
          key={`${x}-${y}`}
          x={x}
          y={y}
          width={BAR_WIDTH}
          height={height}
          rx={BAR_WIDTH / 2}
          style={speaking ? ({ "--i": index } as React.CSSProperties) : undefined}
        />
      ))}
    </svg>
  )
}
