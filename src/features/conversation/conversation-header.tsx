"use client"

import { Ellipsis, Trash2 } from "lucide-react"
import { useRouter } from "next/navigation"
import { useState } from "react"

import { TopBar } from "@/components/layout/top-bar"
import { Button } from "@/components/ui/button"
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog"
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from "@/components/ui/dropdown-menu"
import type { Conversation } from "@/core/conversation/conversation"
import { useConversationActions } from "@/features/conversations/conversations-provider"

export function ConversationHeader({ conversation }: { conversation: Conversation }) {
  const router = useRouter()
  const { remove } = useConversationActions()
  const [confirming, setConfirming] = useState(false)

  return (
    <>
      <TopBar
        className="border-b"
        actions={
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <Button variant="ghost" aria-label="Plus d'actions" className="size-11 text-muted-foreground md:size-9">
                <Ellipsis className="size-5 md:size-4" />
              </Button>
            </DropdownMenuTrigger>
            <DropdownMenuContent align="end" className="w-56">
              <DropdownMenuItem variant="destructive" onSelect={() => setConfirming(true)} className="max-md:h-11">
                <Trash2 /> Supprimer la conversation
              </DropdownMenuItem>
            </DropdownMenuContent>
          </DropdownMenu>
        }
      >
        <h1 className="truncate px-1 text-sm font-medium" title={conversation.title}>
          {conversation.title}
        </h1>
      </TopBar>

      <Dialog open={confirming} onOpenChange={setConfirming}>
        <DialogContent className="sm:max-w-md">
          <DialogHeader>
            <DialogTitle>Supprimer cette conversation ?</DialogTitle>
            <DialogDescription>« {conversation.title} » sera retirée de l&apos;historique de cet appareil.</DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button variant="outline" onClick={() => setConfirming(false)} className="max-sm:h-11">
              Annuler
            </Button>
            <Button
              variant="destructive"
              className="max-sm:h-11"
              onClick={() => {
                setConfirming(false)
                router.push("/")
                remove(conversation.id)
              }}
            >
              Supprimer
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  )
}
