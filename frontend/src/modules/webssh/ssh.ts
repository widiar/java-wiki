import { reactive } from 'vue'
import { RequestError, message } from '../wiki/api'

export type SshSession = { id: string; name: string; host: string; port: number; username: string; savedPassword: boolean }
export type SftpEntry = { name: string; path: string; dir: boolean; size: number; modified: number }
/** First WebSocket message: a saved session, or ad-hoc credentials from an Infrastructure card. */
export type OpenTarget = { session: string; password?: string } | { host: string; port: number; username: string; password: string; label: string }

export const UPLOAD_LIMIT = 100 * 1024 * 1024

// Handoff from Infrastructure "Open SSH": kept in memory only, never in the URL.
let pending: OpenTarget | undefined
export function openSsh(target: OpenTarget) {
  pending = target
  location.hash = 'ssh'
}
export function takePending() {
  const target = pending
  pending = undefined
  return target
}

/** User-facing message for a failed SFTP request (status codes from SshService.failure). */
export function sftpMessage(error: unknown) {
  if (!(error instanceof RequestError)) return message(error)
  return ({ 404: 'File or folder not found.', 409: 'A file or folder with that name already exists.',
    410: 'Connection closed. Reconnect the session.', 413: 'File is larger than 100 MB.',
    422: 'Permission denied on the server.', 502: 'Server rejected the file operation.' } as Record<number, string>)[error.status]
    ?? error.message
}

export function size(bytes: number) {
  if (bytes < 1024) return bytes + ' B'
  const units = ['KB', 'MB', 'GB', 'TB']
  let value = bytes / 1024, unit = 0
  while (value >= 1024 && unit < units.length - 1) { value /= 1024; unit++ }
  return value.toFixed(value < 10 ? 1 : 0) + ' ' + units[unit]
}

export function join(dir: string, name: string) {
  return (dir.endsWith('/') ? dir : dir + '/') + name
}

export function parent(path: string) {
  const cut = path.replace(/\/+$/, '').lastIndexOf('/')
  return cut <= 0 ? '/' : path.slice(0, cut)
}

/** Typed directory to a clean absolute path; accepts "~", ".." and paths relative to `cwd`. */
export function resolvePath(input: string, cwd: string, home: string) {
  const full = /^~(\/|$)/.test(input) ? home + input.slice(1) : input.startsWith('/') ? input : join(cwd, input)
  const parts: string[] = []
  for (const part of full.split('/')) {
    if (part === '..') parts.pop()
    else if (part && part !== '.') parts.push(part)
  }
  return '/' + parts.join('/')
}

export type SortKey = 'name' | 'size' | 'modified'
/** Folders first, then by the chosen key. `entries` must be in the server's name order, which also breaks ties. */
export function sortEntries(entries: SftpEntry[], by: SortKey, desc: boolean) {
  const base = by === 'name' && desc ? [...entries].reverse() : [...entries]
  // Folders show no size, so sorting by size leaves them in name order.
  const value = (e: SftpEntry) => by === 'name' || (by === 'size' && e.dir) ? 0 : e[by]
  return base.sort((a, b) => Number(b.dir) - Number(a.dir)
    || (value(a) - value(b)) * (desc ? -1 : 1))
}

const COLUMN_LIMITS = { name: [80, 600], size: [40, 160] } as const
/** File list column widths in px, shared by all open connections and remembered per browser. */
export const columns = reactive({
  name: Number(localStorage.getItem('dms-ssh-name-width')) || 140,
  size: Number(localStorage.getItem('dms-ssh-size-width')) || 50,
})
export function resizeColumn(column: keyof typeof columns, width: number) {
  const [min, max] = COLUMN_LIMITS[column]
  columns[column] = Math.min(max, Math.max(min, Math.round(width)))
  localStorage.setItem('dms-ssh-' + column + '-width', String(columns[column]))
}

/** Local time as "2026-12-30 14:05" (the sv-SE format): fixed width, so the column lines up. */
export function modifiedTime(millis: number) {
  return millis ? new Date(millis).toLocaleString('sv-SE', { dateStyle: 'short', timeStyle: 'short' }) : '–'
}

export function connectionPath(id: string, action: string, path?: string) {
  return 'ssh/connections/' + encodeURIComponent(id) + '/' + action + (path === undefined ? '' : '?path=' + encodeURIComponent(path))
}

/** Free name for a pasted copy: "app.jar" -> "app copy.jar", then "app copy 2.jar". */
export function copyName(name: string, taken: string[]) {
  if (!taken.includes(name)) return name
  const dot = name.lastIndexOf('.')
  const [stem, ext] = dot > 0 ? [name.slice(0, dot), name.slice(dot)] : [name, '']
  for (let n = 1; ; n++) {
    const candidate = stem + ' copy' + (n > 1 ? ' ' + n : '') + ext
    if (!taken.includes(candidate)) return candidate
  }
}
