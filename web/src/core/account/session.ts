/** Who uses Griote AI: signed in with a Griote Project account, or not. */
export interface SessionState {
  authenticated: boolean
  firstName: string | null
  /** No account but a development stand-in: outside production only. */
  development: boolean
  /** False when this deployment cannot sign in (no Griote Platform configured). */
  loginAvailable: boolean
}

export type SignInResult = { ok: true; firstName: string | null } | { ok: false; message: string }

export interface SessionGateway {
  current(): Promise<SessionState>
  signIn(email: string, password: string): Promise<SignInResult>
  signOut(): Promise<void>
}

export const SIGNED_OUT: SessionState = { authenticated: false, firstName: null, development: false, loginAvailable: false }
