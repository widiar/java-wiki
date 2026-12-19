import { EXPANDED_LIMIT, parseXml, type Diagram } from './readDiagram'

/**
 * Returns the mxGraphModel of a draw.io page. Compressed pages are base64 + raw deflate +
 * URI encoding; they are inflated as a stream and aborted once the output passes `limit`,
 * so a small "zip bomb" file cannot exhaust memory.
 */
export async function decodePage(page: Diagram, limit = EXPANDED_LIMIT): Promise<Element> {
  if (page.model) return page.model
  if (!page.compressed) throw new Error('No diagram in this page.')
  let decoded = ''
  try {
    const bytes = Uint8Array.from(atob(page.compressed), c => c.charCodeAt(0))
    const input = new ReadableStream<Uint8Array<ArrayBuffer>>({
      start(controller) { controller.enqueue(bytes); controller.close() },
    })
    const stream = input.pipeThrough(new DecompressionStream('deflate-raw'))
    const reader = stream.getReader()
    const text = new TextDecoder('utf-8', { fatal: true })
    let size = 0
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      size += value.byteLength
      if (size > limit) {
        await reader.cancel()
        throw new RangeError('Expanded page exceeds the 20 MiB limit.')
      }
      decoded += text.decode(value, { stream: true })
    }
    decoded = decodeURIComponent(decoded + text.decode())
  } catch (e) {
    if (e instanceof RangeError) throw e
    throw new Error('Unable to decompress this draw.io page.', { cause: e })
  }
  const model = parseXml(decoded)
  if (model.tagName !== 'mxGraphModel') throw new Error('Invalid diagram model.')
  return model
}
