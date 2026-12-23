export type Sleep = (ms: number, signal: AbortSignal) => Promise<void>

export const sleep: Sleep = (ms, signal) =>
  new Promise((resolve, reject) => {
    if (signal.aborted) return reject(signal.reason)
    const timer = setTimeout(resolve, ms)
    signal.addEventListener(
      "abort",
      () => {
        clearTimeout(timer)
        reject(signal.reason)
      },
      { once: true },
    )
  })

/** Splits text into pieces of a few words, keeping spaces and line breaks, as a model streams. */
export function chunkText(text: string, wordsPerChunk: number): string[] {
  const words = text.match(/\S+\s*/g) ?? []
  const chunks: string[] = []
  for (let index = 0; index < words.length; index += wordsPerChunk) {
    chunks.push(words.slice(index, index + wordsPerChunk).join(""))
  }
  return chunks
}
