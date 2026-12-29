"use client"

import { useCallback, useEffect, useRef, useState } from "react"

const THRESHOLD = 96

/**
 * Keeps a scroll container pinned to its end while content grows, unless the reader has
 * scrolled up to read: then it lets them be and offers a way back down.
 */
export function useStickToBottom<TScroll extends HTMLElement, TContent extends HTMLElement>() {
  const scrollRef = useRef<TScroll>(null)
  const contentRef = useRef<TContent>(null)
  const stuck = useRef(true)
  const [atBottom, setAtBottom] = useState(true)

  const scrollToBottom = useCallback((behavior: ScrollBehavior = "smooth") => {
    const element = scrollRef.current
    if (!element) return
    stuck.current = true
    element.scrollTo({ top: element.scrollHeight, behavior })
  }, [])

  useEffect(() => {
    const element = scrollRef.current
    const content = contentRef.current
    if (!element || !content) return

    element.scrollTop = element.scrollHeight

    function onScroll() {
      if (!element) return
      const near = element.scrollHeight - element.scrollTop - element.clientHeight < THRESHOLD
      stuck.current = near
      setAtBottom(near)
    }

    const observer = new ResizeObserver(() => {
      if (stuck.current) element.scrollTop = element.scrollHeight
    })
    observer.observe(content)
    element.addEventListener("scroll", onScroll, { passive: true })
    return () => {
      observer.disconnect()
      element.removeEventListener("scroll", onScroll)
    }
  }, [])

  return { scrollRef, contentRef, atBottom, scrollToBottom }
}
