import type { Metadata } from "next"
import { Suspense } from "react"

import { ConversationView } from "@/features/conversation/conversation-view"

export const metadata: Metadata = { title: "Conversation" }

/** Conversations live in the browser, so their ids are only known at request time. */
export default function ConversationPage({ params }: PageProps<"/c/[id]">) {
  return (
    <Suspense fallback={<div className="h-full" aria-busy />}>
      <Conversation params={params} />
    </Suspense>
  )
}

async function Conversation({ params }: { params: PageProps<"/c/[id]">["params"] }) {
  const { id } = await params
  return <ConversationView key={id} id={id} />
}
