export class RequestError extends Error {
  constructor(public status: number) {
    super(status === 409 ? 'Data telah berubah atau sudah ada. Salin draf sebelum memuat ulang.' :
      status === 401 || status === 403 ? 'Sesi berakhir. Silakan masuk kembali.' :
      status === 404 ? 'Data tidak ditemukan.' : 'Permintaan gagal. Periksa masukan dan coba lagi.')
  }
}

export async function api<T>(path: string, method = 'GET', data?: unknown): Promise<T> {
  const headers = new Headers()
  if (method !== 'GET') {
    const response = await fetch('/api/csrf', { cache: 'no-store' })
    if (!response.ok) throw new RequestError(response.status)
    const { header, token } = await response.json()
    headers.set(header, token)
  }
  const body = data instanceof FormData ? data : JSON.stringify(data)
  if (typeof body === 'string') headers.set('Content-Type', 'application/json')
  const result = await fetch('/api/' + path, { method, body, headers })
  if (!result.ok) throw new RequestError(result.status)
  return result.status === 204 ? undefined as T : result.json()
}

export function message(error: unknown) {
  return error instanceof RequestError ? error.message : 'Koneksi gagal. Silakan coba lagi.'
}
