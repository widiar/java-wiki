export type Item = { id: number; space: number; parent: number | null; title: string; slug?: string; spaceSlug?: string }

export function pageHref(item: Item) {
  return item.slug && item.spaceSlug ? `#/${item.spaceSlug}/${item.slug}` : '#page-' + item.id
}

/** The page a hash names: #/space/page, or the legacy #page-<id>. */
export async function pageFromHash(hash: string, items: Item[], resolve: (query: string) => Promise<number>) {
  if (!hash || hash === '#') return 0 // The shared Home page lives outside the space tree.
  const legacy = hash.match(/^#page-(\d+)$/)?.[1]
  if (legacy) return Number(legacy)
  const [, space, slug] = hash.match(/^#\/([^/]+)\/([^/]+)$/) ?? []
  if (!space || !slug) return undefined
  const [s, p] = [decodeURIComponent(space), decodeURIComponent(slug)]
  return items.find(item => item.spaceSlug === s && item.slug === p)?.id ??
    await resolve(new URLSearchParams({ space: s, slug: p }).toString())
}

/** Show the canonical slug URL without a new history entry. Returns the hash now shown. */
export function canonicalHash(items: Item[], id: number | undefined) {
  const item = items.find(p => p.id === id)
  if (item && location.hash !== pageHref(item)) history.replaceState(history.state, '', location.pathname + location.search + pageHref(item))
  return location.hash
}

export function branch(items: Item[], id: number) {
  const pages = new Map(items.map(item => [item.id, item]))
  const path: Item[] = []
  let item = pages.get(id)
  while (item) {
    path.unshift(item)
    pages.delete(item.id)
    item = item.parent ? pages.get(item.parent) : undefined
  }
  return path
}

export function destinations(items: Item[], id: number) {
  const space = items.find(item => item.id === id)?.space
  return items.filter(item => item.space === space && !branch(items, item.id).some(p => p.id === id))
}
