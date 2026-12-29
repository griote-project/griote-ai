"use client"

import { Check, Copy, RotateCcw, ThumbsDown, ThumbsUp } from "lucide-react"
import { useEffect, useState } from "react"

import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip"
import type { Feedback } from "@/core/conversation/conversation"
import { cn } from "@/lib/utils"

import { toPlainText } from "./plain-text"

interface MessageActionsProps {
  content: string
  feedback?: Feedback
  /** Absent when the answer cannot be rated. */
  onRate?: (feedback: Feedback) => void
  /** Present on the last answer only. */
  onRegenerate?: () => void
}

const BUTTON =
  "grid size-11 place-items-center rounded-md text-subtle-foreground transition-colors hover:bg-muted hover:text-foreground active:bg-muted sm:size-8 [&_svg]:size-4"

export function MessageActions({ content, feedback, onRate, onRegenerate }: MessageActionsProps) {
  const [copied, setCopied] = useState(false)

  useEffect(() => {
    if (!copied) return
    const timer = setTimeout(() => setCopied(false), 1600)
    return () => clearTimeout(timer)
  }, [copied])

  async function copy() {
    try {
      await navigator.clipboard.writeText(toPlainText(content))
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <div className="flex items-center" role="toolbar" aria-label="Actions sur la réponse">
      <Action label={copied ? "Copié" : "Copier la réponse"} onClick={copy}>
        {copied ? <Check className="text-success" /> : <Copy />}
      </Action>
      {onRate && (
        <>
          <Action label="Réponse utile" pressed={feedback === "up"} onClick={() => onRate("up")}>
            <ThumbsUp className={cn(feedback === "up" && "fill-current text-foreground")} />
          </Action>
          <Action label="Réponse peu utile" pressed={feedback === "down"} onClick={() => onRate("down")}>
            <ThumbsDown className={cn(feedback === "down" && "fill-current text-foreground")} />
          </Action>
        </>
      )}
      {onRegenerate && (
        <Action label="Régénérer la réponse" onClick={onRegenerate}>
          <RotateCcw />
        </Action>
      )}
      <span className="sr-only" aria-live="polite">
        {copied ? "Réponse copiée" : feedback ? "Merci pour votre avis" : ""}
      </span>
    </div>
  )
}

function Action({ label, pressed, onClick, children }: { label: string; pressed?: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <Tooltip>
      <TooltipTrigger asChild>
        <button type="button" onClick={onClick} aria-label={label} aria-pressed={pressed} className={BUTTON}>
          {children}
        </button>
      </TooltipTrigger>
      <TooltipContent>{label}</TooltipContent>
    </Tooltip>
  )
}
