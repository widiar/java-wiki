export type Item = { id: number; space: number; parent: number | null; title: string }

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
