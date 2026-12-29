import { createHmac } from "node:crypto"

/**
 * Development relay to the Griote AI backend. It signs, on the server, a short-lived token for one
 * fixed development user, so the browser never holds the secret. There is no login yet (the
 * identity provider is an open question of the architecture dossier): it refuses to run in
 * production, where every visitor would share that user.
 */
const API_URL = process.env.GRIOTE_API_URL
const SECRET = process.env.GRIOTE_DEV_JWT_SECRET
const SUBJECT = process.env.GRIOTE_DEV_SUBJECT ?? "dev-browser"
const SEGMENT = /^[A-Za-z0-9_-]+$/
const PASSED_HEADERS = ["content-type", "retry-after", "cache-control"]

type Context = { params: Promise<{ path: string[] }> }

function devToken(): string {
  const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url")
  const now = Math.floor(Date.now() / 1000)
  const unsigned = `${encode({ alg: "HS256", typ: "JWT" })}.${encode({ sub: SUBJECT, iat: now, exp: now + 300 })}`
  return `${unsigned}.${createHmac("sha256", SECRET ?? "").update(unsigned).digest("base64url")}`
}

async function relay(request: Request, context: Context): Promise<Response> {
  if (process.env.NODE_ENV === "production") {
    return Response.json({ detail: "Ce relais de développement est désactivé en production." }, { status: 404 })
  }
  if (!API_URL || !SECRET) {
    return Response.json({ detail: "Le backend de Griote AI n'est pas configuré (GRIOTE_API_URL, GRIOTE_DEV_JWT_SECRET)." }, { status: 503 })
  }
  const { path } = await context.params
  if (!path.every((segment) => SEGMENT.test(segment))) {
    return Response.json({ detail: "Requête invalide." }, { status: 400 })
  }
  const target = new URL(`/api/${path.join("/")}${new URL(request.url).search}`, API_URL)
  const hasBody = request.method !== "GET" && request.method !== "DELETE"
  const upstream = await fetch(target, {
    method: request.method,
    headers: {
      Authorization: `Bearer ${devToken()}`,
      Accept: request.headers.get("accept") ?? "application/json",
      ...(hasBody ? { "Content-Type": request.headers.get("content-type") ?? "application/json" } : {}),
    },
    body: hasBody ? await request.text() : undefined,
    signal: request.signal,
    cache: "no-store",
  })
  const headers = new Headers()
  for (const name of PASSED_HEADERS) {
    const value = upstream.headers.get(name)
    if (value) headers.set(name, value)
  }
  // Streamed through as it comes: the answer is read while it is written.
  return new Response(upstream.body, { status: upstream.status, headers })
}

export const GET = relay
export const POST = relay
export const DELETE = relay
