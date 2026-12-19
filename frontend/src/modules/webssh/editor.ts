import type { StreamParser } from '@codemirror/language'

/** Larger files are downloaded instead; the server buffers bodies up to this size before writing. */
export const EDIT_LIMIT = 2 * 1024 * 1024

export type TextFile = { text: string; bom: boolean; crlf: boolean }

/** UTF-8 text only: binary (NUL bytes) or invalid UTF-8 returns undefined. */
export function decodeText(bytes: Uint8Array): TextFile | undefined {
  if (bytes.includes(0)) return
  const bom = bytes[0] === 0xef && bytes[1] === 0xbb && bytes[2] === 0xbf
  try {
    const text = new TextDecoder('utf-8', { fatal: true, ignoreBOM: true }).decode(bom ? bytes.subarray(3) : bytes)
    return { text, bom, crlf: text.includes('\r\n') }
  } catch { return }
}

export function encodeText(text: string, bom: boolean) {
  return new Blob([bom ? '\uFEFF' + text : text])
}

// Legacy modes are tiny and loaded only for the file type that needs them.
/** Syntax mode for a file name, by extension or well-known name; undefined = plain text. */
export async function syntax(name: string): Promise<StreamParser<unknown> | undefined> {
  const file = name.toLowerCase()
  const ext = file.includes('.') ? file.slice(file.lastIndexOf('.') + 1) : ''
  if (file === 'dockerfile' || file.startsWith('dockerfile.')) return (await import('@codemirror/legacy-modes/mode/dockerfile')).dockerFile
  if (file.includes('nginx')) return (await import('@codemirror/legacy-modes/mode/nginx')).nginx
  if (['sh', 'bash', 'zsh'].includes(ext) || ['.bashrc', '.profile', '.bash_profile', '.zshrc'].includes(file))
    return (await import('@codemirror/legacy-modes/mode/shell')).shell
  if (['yml', 'yaml'].includes(ext)) return (await import('@codemirror/legacy-modes/mode/yaml')).yaml
  if (ext === 'json') return (await import('@codemirror/legacy-modes/mode/javascript')).json
  if (['js', 'mjs', 'cjs'].includes(ext)) return (await import('@codemirror/legacy-modes/mode/javascript')).javascript
  if (ext === 'ts') return (await import('@codemirror/legacy-modes/mode/javascript')).typescript
  if (['xml', 'html', 'htm'].includes(ext)) return (await import('@codemirror/legacy-modes/mode/xml')).xml
  if (ext === 'py') return (await import('@codemirror/legacy-modes/mode/python')).python
  if (ext === 'sql') return (await import('@codemirror/legacy-modes/mode/sql')).standardSQL
  if (ext === 'toml') return (await import('@codemirror/legacy-modes/mode/toml')).toml
  if (['env', 'properties', 'ini', 'conf', 'cfg'].includes(ext) || file.startsWith('.env'))
    return (await import('@codemirror/legacy-modes/mode/properties')).properties
}
