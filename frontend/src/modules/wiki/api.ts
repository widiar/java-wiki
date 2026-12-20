export class RequestError extends Error {
  constructor(public status: number) {
    super(status === 409 ? 'Data changed or already exists. Copy your draft before reloading.' :
      status === 401 || status === 403 ? 'Session expired. Sign in again.' :
      status === 404 ? 'Page or item not found.' : 'Request failed. Check your input and try again.')
  }
}

/**
 * Calls `/api/<path>`. Non-GET requests first fetch a CSRF token and send it as a header.
 * Plain objects go as JSON; FormData/Blob as-is. A 401 fires `session-expired` and a 403 fires
 * `session-check` on window, so the shell can react; any non-2xx throws RequestError.
 */
export async function request(path: string, method = 'GET', data?: unknown, signal?: AbortSignal): Promise<Response> {
  const headers = new Headers()
  if (method !== 'GET') {
    const response = await fetch('/api/csrf', { cache: 'no-store' })
    if (!response.ok) throw new RequestError(response.status)
    const { header, token } = await response.json()
    headers.set(header, token)
  }
  const body = data instanceof FormData || data instanceof Blob ? data : JSON.stringify(data)
  if (typeof body === 'string') headers.set('Content-Type', 'application/json')
  const result = await fetch('/api/' + path, { method, body, headers, signal })
  if (result.status === 401) window.dispatchEvent(new Event('session-expired'))
  if (result.status === 403) window.dispatchEvent(new Event('session-check'))
  if (!result.ok) throw new RequestError(result.status)
  return result
}

export async function api<T>(path: string, method = 'GET', data?: unknown, signal?: AbortSignal): Promise<T> {
  const result = await request(path,method,data,signal)
  return result.status === 204 ? undefined as T : result.json()
}

export function message(error: unknown) {
  return error instanceof RequestError ? error.message : 'Connection failed. Try again.'
}
