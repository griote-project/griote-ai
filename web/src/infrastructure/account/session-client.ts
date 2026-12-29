import { SIGNED_OUT, type SessionGateway, type SessionState, type SignInResult } from "@/core/account/session"

/** The session routes of this app (app/api/session): the token itself stays in an httpOnly cookie. */
export function createSessionClient(baseUrl = "/api/session", request: typeof fetch = (input, init) => fetch(input, init)): SessionGateway {
  return {
    async current(): Promise<SessionState> {
      const response = await request(baseUrl, { headers: { Accept: "application/json" }, cache: "no-store" }).catch(() => null)
      if (!response?.ok) return SIGNED_OUT
      return (await response.json()) as SessionState
    },
    async signIn(email, password): Promise<SignInResult> {
      const response = await request(baseUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, password }),
      }).catch(() => null)
      if (!response) return { ok: false, message: "Connexion impossible. Vérifiez votre réseau." }
      const body = (await response.json().catch(() => ({}))) as { firstName?: string | null; detail?: string }
      return response.ok ? { ok: true, firstName: body.firstName ?? null } : { ok: false, message: body.detail ?? "La connexion a échoué." }
    },
    async signOut() {
      await request(baseUrl, { method: "DELETE" }).catch(() => undefined)
    },
  }
}
