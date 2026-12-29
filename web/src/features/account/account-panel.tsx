"use client"

import { LogIn, LogOut, UserRound } from "lucide-react"
import { useEffect, useId, useState } from "react"

import { Button } from "@/components/ui/button"
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog"
import { GRIOTE_PROJECT } from "@/config/site"
import { SIGNED_OUT, type SessionState } from "@/core/account/session"
import { useServices } from "@/services/services-provider"

/**
 * Signing in with the Griote Project account, in the sidebar. The password goes to Griote
 * Project's own login through this app's server; Griote AI keeps only the session it returns.
 */
export function AccountPanel() {
  const { session } = useServices()
  const [state, setState] = useState<SessionState | null>(null)
  const [open, setOpen] = useState(false)

  useEffect(() => {
    if (!session) return
    let cancelled = false
    void session.current().then((current) => {
      if (!cancelled) setState(current)
    })
    return () => {
      cancelled = true
    }
  }, [session])

  if (!session || !state) return null

  if (state.authenticated) {
    return (
      <div className="mb-2 flex items-center gap-2 px-1">
        <UserRound className="size-4 shrink-0 text-muted-foreground" aria-hidden />
        <span className="min-w-0 flex-1 truncate text-sm">{state.firstName ?? "Connecté"}</span>
        <Button
          variant="ghost"
          className="h-11 px-2 text-sm text-muted-foreground md:h-8"
          onClick={async () => {
            await session.signOut()
            setState(SIGNED_OUT)
            // A full load on purpose: the services and the conversations in memory belong to the
            // account that just left, and must not survive into the next one.
            // eslint-disable-next-line @next/next/no-location-assign-relative-destination
            window.location.assign("/")
          }}
        >
          <LogOut className="size-4" aria-hidden />
          Se déconnecter
        </Button>
      </div>
    )
  }

  return (
    <>
      {state.loginAvailable && (
        <Button variant="outline" className="mb-2 h-11 w-full justify-start gap-2 text-sm md:h-9" onClick={() => setOpen(true)}>
          <LogIn className="size-4" aria-hidden />
          Se connecter avec {GRIOTE_PROJECT.name}
        </Button>
      )}
      {state.development && <p className="mb-2 px-1 text-xs text-muted-foreground">Session de développement, sans compte.</p>}
      <SignInDialog open={open} onOpenChange={setOpen} onSignedIn={() => window.location.reload()} />
    </>
  )
}

function SignInDialog({ open, onOpenChange, onSignedIn }: { open: boolean; onOpenChange: (open: boolean) => void; onSignedIn: () => void }) {
  const { session } = useServices()
  const [error, setError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const emailId = useId()
  const passwordId = useId()

  async function submit(form: FormData) {
    if (!session) return
    setPending(true)
    setError(null)
    const result = await session.signIn(String(form.get("email") ?? ""), String(form.get("password") ?? ""))
    setPending(false)
    if (result.ok) onSignedIn()
    else setError(result.message)
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-sm">
        <DialogHeader>
          <DialogTitle>Se connecter</DialogTitle>
          <DialogDescription>Utilisez votre compte {GRIOTE_PROJECT.name}. Vos conversations vous suivent sur tous vos appareils.</DialogDescription>
        </DialogHeader>
        <form action={submit} className="grid gap-3">
          <label htmlFor={emailId} className="grid gap-1 text-sm">
            Adresse e-mail
            <input
              id={emailId}
              name="email"
              type="email"
              autoComplete="email"
              required
              className="h-11 rounded-lg border bg-background px-3 text-base outline-none focus-visible:border-border-strong md:text-sm"
            />
          </label>
          <label htmlFor={passwordId} className="grid gap-1 text-sm">
            Mot de passe
            <input
              id={passwordId}
              name="password"
              type="password"
              autoComplete="current-password"
              required
              className="h-11 rounded-lg border bg-background px-3 text-base outline-none focus-visible:border-border-strong md:text-sm"
            />
          </label>
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
          <Button type="submit" className="h-11" disabled={pending}>
            {pending ? "Connexion…" : "Se connecter"}
          </Button>
          <a href={`${GRIOTE_PROJECT.url}`} target="_blank" rel="noreferrer" className="text-center text-xs text-muted-foreground underline-offset-4 hover:underline">
            Pas encore de compte ? Créez-le sur {GRIOTE_PROJECT.host}
          </a>
        </form>
      </DialogContent>
    </Dialog>
  )
}
