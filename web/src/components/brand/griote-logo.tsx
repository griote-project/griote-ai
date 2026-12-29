import Link from "next/link"

import { cn } from "@/lib/utils"

import { GrioteMark } from "./griote-mark"

interface GrioteLogoProps {
  className?: string
}

export function GrioteLogo({ className }: GrioteLogoProps) {
  return (
    <Link href="/" className={cn("group inline-flex items-center gap-2 rounded-md", className)} aria-label="Griote AI, nouvelle conversation">
      <GrioteMark className="size-7" />
      <span className="flex items-baseline gap-1.5 leading-none">
        <span className="text-[0.95rem] font-semibold tracking-[0.06em] uppercase">Griote</span>
        <span className="font-serif text-[1.05rem] italic text-muted-foreground">ai</span>
      </span>
    </Link>
  )
}
