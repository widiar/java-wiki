import { Extension } from '@tiptap/core'

export const areas = ['header', 'body', 'border'] as const
export type Area = typeof areas[number]
/** Black or white text, whichever reads better on `hex` (WCAG relative luminance). */
export function ink(hex: string) {
  const channels = [1, 3, 5].map(i => parseInt(hex.slice(i, i + 2), 16) / 255)
    .map(c => c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4)
  return channels[0] * 0.2126 + channels[1] * 0.7152 + channels[2] * 0.0722 > 0.179 ? '#000' : '#fff'
}

export const TableColors = Extension.create({
  name: 'tableColors',
  addGlobalAttributes() {
    const attributes = Object.fromEntries(areas.map(area => {
      const key = area + 'Color'
      const attribute = 'data-table-' + area
      const valid = (color: unknown): color is string => typeof color === 'string' && /^#[0-9a-f]{6}$/i.test(color)
      return [key, {
        default: null,
        parseHTML(element: HTMLElement) {
          const color = element.getAttribute(attribute)
          return valid(color) ? color : null
        },
        renderHTML(attrs: Record<string, unknown>) {
          const color = attrs[key]
          if (!valid(color)) return {}
          const text = area === 'border' ? '' : '; --' + area + '-ink:' + ink(color)
          return { [attribute]: color, style: '--table-' + area + ':' + color + text }
        },
      }]
    }))
    return [
      { types: ['table'], attributes },
      { types: ['tableCell', 'tableHeader'], attributes: {
        cellFill: cellColor('cellFill', 'data-cell-fill', 'background-color'),
        cellInk: cellColor('cellInk', 'data-cell-ink', 'color'),
      } },
    ]
  },
})

function cellColor(key: string, attribute: string, property: string) {
  const valid = (value: unknown): value is string => typeof value === 'string' && /^#[0-9a-f]{6}$/i.test(value)
  return {
    default: null,
    parseHTML(element: HTMLElement) {
      const value = element.getAttribute(attribute)
      return valid(value) ? value : null
    },
    renderHTML(attrs: Record<string, unknown>) {
      const value = attrs[key]
      if (!valid(value)) return {}
      const contrast = key === 'cellFill' && !valid(attrs.cellInk) ? ';color:' + ink(value) : ''
      return { [attribute]: value, style: property + ':' + value + contrast }
    },
  }
}
