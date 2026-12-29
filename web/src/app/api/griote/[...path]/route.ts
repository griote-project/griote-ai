import { cookies } from "next/headers"

import { developmentToken, SESSION_COOKIE, claims } from "@/server/session"

/**
 * The backend-for-frontend of Griote AI: the browser calls /api/griote/..., this server adds the
 * user's token from the session cookie and forwards to the backend's /api/..., streaming the
 * answer through as it comes. The token never reaches page scripts. Outside production, without
 * a session, a development token stands in (server/session.ts).
 */
const API_URL = process.env.GRIOTE_API_URL
const SEGMENT = /^[A-Za-z0-9_-]+$/
const PASSED_RESPONSE_HEADERS = ["content-type", "retry-after", "cache-control", "x-griote-stream"]
const PASSED_REQUEST_HEADERS = ["last-event-id", "x-correlation-id"]

type Context = { params: Promise<{ path: string[] }> }

async function relay(request: Request, context: Context): Promise<Response> {
  if (!API_URL) {
    return Response.json({ detail: "Le backend de Griote AI n'est pas configuré (GRIOTE_API_URL)." }, { status: 503 })
  }
  const jar = await cookies()
  const session = jar.get(SESSION_COOKIE)?.value
  const token = claims(session) ? session : developmentToken()
  if (!token) {
    return Response.json({ detail: "Connectez-vous avec votre compte Griote Project pour poser une question." }, { status: 401 })
  }
  const { path } = await context.params
  if (!path.every((segment) => SEGMENT.test(segment))) {
    return Response.json({ detail: "Requête invalide." }, { status: 400 })
  }
  const target = new URL(`/api/${path.join("/")}${new URL(request.url).search}`, API_URL)
  const hasBody = request.method !== "GET" && request.method !== "DELETE"
  const headers: Record<string, string> = {
    Authorization: `Bearer ${token}`,
    Accept: request.headers.get("accept") ?? "application/json",
  }
  for (const name of PASSED_REQUEST_HEADERS) {
    const value = request.headers.get(name)
    if (value) headers[name] = value
  }
  if (hasBody) headers["Content-Type"] = request.headers.get("content-type") ?? "application/json"

  const upstream = await fetch(target, {
    method: request.method,
    headers,
    body: hasBody ? await request.text() : undefined,
    signal: request.signal,
    cache: "no-store",
  }).catch(() => null)
  if (!upstream) {
    return Response.json({ detail: "Le service Griote AI ne répond pas. Réessayez dans un instant." }, { status: 502 })
  }
  const passed = new Headers({ "X-Accel-Buffering": "no" })
  for (const name of PASSED_RESPONSE_HEADERS) {
    const value = upstream.headers.get(name)
    if (value) passed.set(name, value)
  }
  return new Response(upstream.body, { status: upstream.status, headers: passed })
}

export const GET = relay
export const POST = relay
export const PUT = relay
export const DELETE = relay
