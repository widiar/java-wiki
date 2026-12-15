export async function currentUser(): Promise<string | null> {
  const response = await fetch('/api/session', { cache: 'no-store' })
  if (response.status === 401) return null
  if (!response.ok) throw new Error('Gagal memeriksa sesi')
  return (await response.json()).username
}

export async function submit(path: string, body?: URLSearchParams) {
  const token = await fetch('/api/csrf', { cache: 'no-store' })
  if (!token.ok) throw new Error('Sesi tidak tersedia')
  const { header, token: value } = await token.json()
  return fetch(path, { method: 'POST', headers: { [header]: value }, body })
}
