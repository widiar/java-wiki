export type Item = { id: number; space: number; parent: number | null; title: string; slug?: string; spaceSlug?: string; icon?: string | null }

/** The sidebar row whose icon is being changed. `kind` is also its API path. */
export type IconTarget = { kind: 'spaces' | 'pages'; id: number; name: string; icon?: string | null }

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

/** Path from the space root down to page `id` (the page included). */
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

/** Pages in the same space that `id` may move under: everything except itself and its descendants. */
export function destinations(items: Item[], id: number, space = items.find(item => item.id === id)?.space) {
  return items.filter(item => item.space === space && !branch(items, item.id).some(p => p.id === id))
}

export type PageMove = { id: number; space: number; parent: number | null; before: number | null }
export function siblings(items: Item[], item: Item) {
  return items.filter(p => p.space === item.space && p.parent === item.parent)
}

/**
 * Turns a sidebar drag-and-drop onto `target` into a move request. `above`/`below` put the page
 * next to `target` among its siblings; `inside` makes it the last child of `target`.
 * Undefined when the drop would put a page inside its own subtree.
 */
export function pageDrop(items: Item[], id: number, target: Item, zone: 'above' | 'below' | 'inside'): PageMove | undefined {
  if (branch(items, target.id).some(p => p.id === id)) return
  if (zone === 'inside') return { id, space: target.space, parent: target.id, before: null }
  const others = siblings(items, target).filter(p => p.id !== id)
  const index = others.findIndex(p => p.id === target.id)
  const before = zone === 'above' ? target.id : others[index + 1]?.id ?? null
  return { id, space: target.space, parent: target.parent, before }
}
