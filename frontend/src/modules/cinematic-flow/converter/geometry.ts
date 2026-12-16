import type { GraphNode, Port } from '../graphModel'

export function style(cell: Element) {
  return new Map((cell.getAttribute('style') || '').split(';').filter(Boolean).map(token => {
    const [key, value = '1'] = token.split('=')
    return [key, value] as const
  }))
}

export function port(cell: Element, end: 'entry' | 'exit', from: GraphNode, to: GraphNode): Port {
  const attrs = style(cell)
  const x = attrs.get(end + 'X')
  const y = attrs.get(end + 'Y')
  if (x === '0') return 'left'
  if (x === '1') return 'right'
  if (y === '0') return 'top'
  if (y === '1') return 'bottom'
  const dx = to.x + to.width / 2 - from.x - from.width / 2
  const dy = to.y + to.height / 2 - from.y - from.height / 2
  if (Math.abs(dy) > Math.abs(dx)) return (dy > 0) === (end === 'exit') ? 'bottom' : 'top'
  return (dx >= 0) === (end === 'exit') ? 'right' : 'left'
}

export function geometry(cell: Element, parents: Element[]) {
  let x = 0, y = 0, width = 0, height = 0
  for (const item of [...parents].reverse().concat(cell)) {
    const rect = item.querySelector('mxGeometry')
    const relative = rect?.getAttribute('relative') === '1'
    x += Number(rect?.getAttribute('x') ?? 0) * (relative ? width : 1)
    y += Number(rect?.getAttribute('y') ?? 0) * (relative ? height : 1)
    width = Number(rect?.getAttribute('width')) || 168
    height = Number(rect?.getAttribute('height')) || 86
  }
  if (![x,y,width,height].every(Number.isFinite) || width < 0 || height < 0) throw new Error('Invalid shape geometry.')
  return { x, y, width, height }
}
