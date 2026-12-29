import { cookies } from "next/headers"

import { claims, developmentToken, SESSION_COOKIE } from "@/server/session"

/**
 * Login with a Griote Project account: the credentials go to Griote Platform's own login
 * (POST /api/auth/login) from this server, and only the access token it returns is kept, in an
 * httpOnly cookie. Griote AI never stores a password.
 */
const PLATFORM_API_URL = process.env.GRIOTE_PLATFORM_API_URL
const MAX_FIELD = 320

interface PlatformLogin {
  accessToken?: string
  user?: { first_name?: string }
}

export async function GET(): Promise<Response> {
  const jar = await cookies()
  const session = claims(jar.get(SESSION_COOKIE)?.value)
  return Response.json({
    authenticated: session !== null,
    firstName: session ? (jar.get(`${SESSION_COOKIE}_name`)?.value ?? null) : null,
    development: session === null && developmentToken() !== null,
    loginAvailable: Boolean(PLATFORM_API_URL),
  })
}

export async function POST(request: Request): Promise<Response> {
  if (!PLATFORM_API_URL) {
    return Response.json({ detail: "La connexion à Griote Project n'est pas configurée (GRIOTE_PLATFORM_API_URL)." }, { status: 503 })
  }
  const body = (await request.json().catch(() => null)) as { email?: unknown; password?: unknown } | null
  const email = typeof body?.email === "string" ? body.email.trim() : ""
  const password = typeof body?.password === "string" ? body.password : ""
  if (!email || !password || email.length > MAX_FIELD || password.length > MAX_FIELD) {
    return Response.json({ detail: "Saisissez votre adresse e-mail et votre mot de passe." }, { status: 400 })
  }

  const upstream = await fetch(new URL("/api/auth/login", PLATFORM_API_URL), {
    method: "POST",
    headers: { "Content-Type": "application/json", Accept: "application/json" },
    body: JSON.stringify({ email, password }),
    cache: "no-store",
  }).catch(() => null)
  if (!upstream) {
    return Response.json({ detail: "Griote Project ne répond pas. Réessayez dans un instant." }, { status: 502 })
  }
  if (!upstream.ok) {
    const status = upstream.status === 429 ? 429 : upstream.status >= 500 ? 502 : 401
    const detail =
      status === 401 ? "Adresse e-mail ou mot de passe incorrect." : status === 429 ? "Trop de tentatives. Patientez quelques minutes." : "Griote Project ne répond pas. Réessayez dans un instant."
    return Response.json({ detail }, { status })
  }
  const login = (await upstream.json()) as PlatformLogin
  const session = claims(login.accessToken)
  if (!login.accessToken || !session) {
    return Response.json({ detail: "Griote Project a renvoyé une session inattendue." }, { status: 502 })
  }

  const jar = await cookies()
  const options = {
    httpOnly: true,
    secure: process.env.NODE_ENV === "production",
    sameSite: "lax" as const,
    path: "/",
    expires: new Date(session.exp * 1000),
  }
  jar.set(SESSION_COOKIE, login.accessToken, options)
  const firstName = login.user?.first_name?.slice(0, 64)
  if (firstName) jar.set(`${SESSION_COOKIE}_name`, firstName, options)
  return Response.json({ authenticated: true, firstName: firstName ?? null })
}

export async function DELETE(): Promise<Response> {
  const jar = await cookies()
  jar.delete(SESSION_COOKIE)
  jar.delete(`${SESSION_COOKIE}_name`)
  return new Response(null, { status: 204 })
}
