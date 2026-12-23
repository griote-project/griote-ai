"use client"

import { ArrowUp, Square } from "lucide-react"
import { useEffect, useId, useLayoutEffect, useRef } from "react"

import { cn } from "@/lib/utils"

interface ComposerProps {
  value: string
  onValueChange: (value: string) => void
  onSubmit: (content: string) => void
  placeholder?: string
  /** An answer is being written: the send button becomes a stop button. */
  streaming?: boolean
  onStop?: () => void
  /** Taller resting height, for the welcome screen on wide screens. */
  roomy?: boolean
  textareaRef?: React.RefObject<HTMLTextAreaElement | null>
  autoFocus?: boolean
}

const MAX_HEIGHT = 240

export function Composer({
  value,
  onValueChange,
  onSubmit,
  placeholder = "Posez une question de recherche…",
  streaming = false,
  onStop,
  roomy = false,
  textareaRef,
  autoFocus,
}: ComposerProps) {
  const inputId = useId()
  const ownTextarea = useRef<HTMLTextAreaElement>(null)
  const textarea = textareaRef ?? ownTextarea
  const canSend = !streaming && value.trim().length > 0

  // On a slow phone the page can be typed into before React takes over; keep those words.
  useEffect(() => {
    const typed = textarea.current?.value
    if (typed) onValueChange(typed)
    // Once, on mount: afterwards the textarea is controlled.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  useLayoutEffect(() => {
    const element = textarea.current
    if (!element) return
    element.style.height = "auto"
    element.style.height = `${Math.min(element.scrollHeight, MAX_HEIGHT)}px`
  }, [value, textarea])

  function submit() {
    if (!canSend) return
    onSubmit(value.trim())
    onValueChange("")
  }

  function handleKeyDown(event: React.KeyboardEvent<HTMLTextAreaElement>) {
    // On touch keyboards Enter inserts a line; sending is the button's job.
    const coarse = window.matchMedia("(pointer: coarse)").matches
    if (event.key === "Enter" && !event.shiftKey && !event.nativeEvent.isComposing && !coarse) {
      event.preventDefault()
      submit()
    }
  }

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault()
        submit()
      }}
      className="relative flex items-end gap-2 rounded-[1.375rem] border border-border-strong/80 bg-card p-1.5 pl-1 shadow-composer transition-[border-color] duration-200 focus-within:border-border-strong dark:border-border-strong"
    >
      <label htmlFor={inputId} className="sr-only">
        Votre question
      </label>
      <textarea
        id={inputId}
        ref={textarea}
        value={value}
        onChange={(event) => onValueChange(event.target.value)}
        onKeyDown={handleKeyDown}
        placeholder={placeholder}
        rows={1}
        autoFocus={autoFocus}
        enterKeyHint="send"
        className={cn(
          "block min-h-11 flex-1 resize-none bg-transparent px-3 py-2.5 text-base leading-6 outline-none placeholder:text-subtle-foreground focus-visible:outline-none sm:text-[0.9375rem]",
          roomy && "sm:min-h-[5.5rem]",
        )}
      />
      {streaming ? (
        <button
          type="button"
          onClick={onStop}
          aria-label="Arrêter la réponse"
          className="mb-0.5 grid size-11 shrink-0 place-items-center rounded-full bg-foreground text-background transition-transform select-none active:scale-95 sm:size-9"
        >
          <Square className="size-3.5 fill-current" />
        </button>
      ) : (
        <button
          type="submit"
          disabled={!canSend}
          aria-label="Envoyer"
          className="mb-0.5 grid size-11 shrink-0 place-items-center rounded-full bg-foreground text-background transition-[background-color,transform] select-none active:scale-95 disabled:bg-muted disabled:text-subtle-foreground sm:size-9"
        >
          <ArrowUp className="size-[1.125rem]" strokeWidth={2.25} />
        </button>
      )}
    </form>
  )
}
