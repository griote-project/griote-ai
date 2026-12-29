"use client"

import { useRouter } from "next/navigation"
import { useEffect, useRef, useState } from "react"

import { GrioteMark } from "@/components/brand/griote-mark"
import { TopBar } from "@/components/layout/top-bar"
import { GRIOTE_AI } from "@/config/site"
import { useConversationActions } from "@/features/conversations/conversations-provider"

import { Composer } from "./composer"
import { DemoNotice } from "./demo-notice"
import { SuggestionList } from "./suggestion-list"
import { SUGGESTIONS } from "./suggestions"

export function WelcomeView() {
  const router = useRouter()
  const { start } = useConversationActions()
  const [value, setValue] = useState("")
  const textarea = useRef<HTMLTextAreaElement>(null)

  // Focus right away with a mouse; on a phone the keyboard would cover the screen uninvited.
  useEffect(() => {
    if (window.matchMedia("(pointer: fine)").matches) textarea.current?.focus()
  }, [])

  function handleSubmit(content: string) {
    router.push(`/c/${start(content)}`)
  }

  function handlePick(prompt: string) {
    setValue(prompt)
    requestAnimationFrame(() => {
      const element = textarea.current
      if (!element) return
      element.focus()
      element.setSelectionRange(prompt.length, prompt.length)
    })
  }

  return (
    <div className="flex h-full flex-col">
      <TopBar />
      <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain">
        {/* On phones the composer sits last and sticks to the bottom, within thumb reach. */}
        <div className="mx-auto flex min-h-full w-full max-w-[46rem] flex-col px-4 sm:px-6">
          <div className="pt-[clamp(0.5rem,7vh,6rem)]">
            <div className="flex items-center gap-3 animate-message-in">
              <GrioteMark className="size-9 sm:size-10" />
              <span className="inline-flex h-6 items-center rounded-full border border-brand/25 bg-brand-soft px-2.5 text-xs font-medium text-brand-ink">
                {GRIOTE_AI.status} · bientôt disponible
              </span>
            </div>
            <h1 className="mt-5 font-serif text-[clamp(1.875rem,1.3rem+2.4vw,2.75rem)] leading-[1.08] font-normal tracking-[-0.022em] animate-message-in [animation-delay:60ms]">
              Quelle question vous occupe aujourd&apos;hui&nbsp;?
            </h1>
            <p className="mt-3 max-w-[54ch] text-[0.9375rem] leading-relaxed text-muted-foreground animate-message-in [animation-delay:120ms]">
              {GRIOTE_AI.tagline}. De la problématique à la bibliographie, il accompagnera votre recherche en
              technologies, en s&apos;appuyant sur les mémoires publiés sur le continent.
            </p>
          </div>

          <div className="sticky bottom-0 z-10 order-last mt-auto bg-background pt-3 pb-safe-3 sm:static sm:order-none sm:mt-8 sm:bg-transparent sm:pt-0 sm:pb-0 animate-message-in [animation-delay:180ms]">
            <Composer
              value={value}
              onValueChange={setValue}
              onSubmit={handleSubmit}
              placeholder="Posez une question de recherche…"
              textareaRef={textarea}
              roomy
            />
            <DemoNotice className="mt-2 sm:hidden" />
          </div>

          <div className="mt-7 pb-6 animate-message-in [animation-delay:240ms] sm:mt-6">
            <SuggestionList suggestions={SUGGESTIONS} onPick={handlePick} />
          </div>

          <DemoNotice className="hidden pt-4 pb-6 sm:mt-auto sm:block" />
        </div>
      </div>
    </div>
  )
}
