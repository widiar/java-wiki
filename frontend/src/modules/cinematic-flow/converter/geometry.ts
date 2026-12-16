import type { Port } from '../graphModel'

export function style(cell: Element) {
  return new Map((cell.getAttribute('style') || '').split(';').filter(Boolean).map(token => {
    const [key, value = '1'] = token.split('=')
    return [key, value] as const
  }))
}

export function port(cell: Element, end: 'entry' | 'exit'): Port {
  const attrs = style(cell)
  const x = attrs.get(end + 'X')
  const y = attrs.get(end + 'Y')
  if (x === '0') return 'left'
  if (x === '1') return 'right'
  if (y === '0') return 'top'
  if (y === '1') return 'bottom'
  return end === 'entry' ? 'left' : 'right'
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
