import { createHmac } from "node:crypto"

/**
 * The user's session with Griote AI: the access token Griote Platform issued at login, kept in
 * an httpOnly cookie, so page scripts never read it. The backend verifies it with the secret it
 * shares with the platform (HS256); this file only reads its expiry, to drop it in time.
 */
export const SESSION_COOKIE = "griote_session"

export interface SessionClaims {
  sub: string
  exp: number
}

export function claims(token: string | undefined): SessionClaims | null {
  if (!token) return null
  const [, payload] = token.split(".")
  if (!payload) return null
  try {
    const parsed = JSON.parse(Buffer.from(payload, "base64url").toString("utf8")) as Partial<SessionClaims>
    if (typeof parsed.sub !== "string" || typeof parsed.exp !== "number") return null
    return parsed.exp * 1000 > Date.now() ? { sub: parsed.sub, exp: parsed.exp } : null
  } catch {
    return null
  }
}

/**
 * Outside production only, and only when GRIOTE_DEV_JWT_SECRET is set: a short-lived token for
 * one fixed development user, so the assistant can be tried without a platform account.
 */
export function developmentToken(): string | null {
  const secret = process.env.GRIOTE_DEV_JWT_SECRET
  if (process.env.NODE_ENV === "production" || !secret) return null
  const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url")
  const now = Math.floor(Date.now() / 1000)
  const subject = process.env.GRIOTE_DEV_SUBJECT ?? "dev-browser"
  const unsigned = `${encode({ alg: "HS256", typ: "JWT" })}.${encode({ sub: subject, iat: now, exp: now + 300 })}`
  return `${unsigned}.${createHmac("sha256", secret).update(unsigned).digest("base64url")}`
}
