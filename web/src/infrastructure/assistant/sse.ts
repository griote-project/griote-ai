export interface ServerSentEvent {
  event: string
  data: string
  /** The `id` field, when the server numbers its events: what Last-Event-ID resumes from. */
  id?: string
}

/**
 * Reads a text/event-stream body into events (WHATWG HTML, "Server-sent events"). EventSource
 * cannot send a POST body, hence this reader on top of fetch.
 */
export async function* readServerSentEvents(body: ReadableStream<Uint8Array>, signal?: AbortSignal): AsyncIterable<ServerSentEvent> {
  const reader = body.getReader()
  const decoder = new TextDecoder()
  let buffer = ""
  try {
    while (!signal?.aborted) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true }).replace(/\r\n?/g, "\n")
      let boundary = buffer.indexOf("\n\n")
      while (boundary >= 0) {
        const event = parse(buffer.slice(0, boundary))
        buffer = buffer.slice(boundary + 2)
        if (event) yield event
        boundary = buffer.indexOf("\n\n")
      }
    }
    const last = parse(buffer)
    if (last && !signal?.aborted) yield last
  } finally {
    reader.releaseLock()
  }
}

function parse(block: string): ServerSentEvent | null {
  let event = "message"
  let id: string | undefined
  const data: string[] = []
  for (const line of block.split("\n")) {
    if (!line || line.startsWith(":")) continue
    const colon = line.indexOf(":")
    const field = colon < 0 ? line : line.slice(0, colon)
    const value = colon < 0 ? "" : line.slice(colon + 1).replace(/^ /, "")
    if (field === "event") event = value
    else if (field === "data") data.push(value)
    else if (field === "id") id = value
  }
  if (!data.length) return null
  return id === undefined ? { event, data: data.join("\n") } : { event, data: data.join("\n"), id }
}
