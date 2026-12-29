"use client"

import { Check, Copy } from "lucide-react"
import { useEffect, useState } from "react"

import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip"

import { toPlainText } from "./plain-text"

export function MessageActions({ content }: { content: string }) {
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
      <Tooltip>
        <TooltipTrigger asChild>
          <button
            type="button"
            onClick={copy}
            aria-label={copied ? "Réponse copiée" : "Copier la réponse"}
            className="grid size-11 place-items-center rounded-md text-subtle-foreground transition-colors hover:bg-muted hover:text-foreground sm:size-8 [&_svg]:size-4"
          >
            {copied ? <Check className="text-success" /> : <Copy />}
          </button>
        </TooltipTrigger>
        <TooltipContent>{copied ? "Copié" : "Copier la réponse"}</TooltipContent>
      </Tooltip>
      <span className="sr-only" aria-live="polite">
        {copied ? "Réponse copiée" : ""}
      </span>
    </div>
  )
}
