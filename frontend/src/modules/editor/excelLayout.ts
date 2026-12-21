import { oversizedSheet } from './excel'
import { unzipSync, strFromU8 } from 'fflate'
import type { Sheet } from 'read-excel-file/browser'

type Colors = { cellFill?: string; cellInk?: string }
type Attributes = Colors & { colspan?: number; rowspan?: number }
export type Layout = Map<string, Attributes | null>
export type Worksheet = Sheet & { layout?: Layout; issue?: string }

function elements(root: Document | Element | undefined, name: string) {
  return root ? Array.from(root.getElementsByTagNameNS('*', name)) : []
}

function position(ref: string) {
  const match = /^([A-Z]{1,3})([1-9]\d{0,6})$/.exec(ref)
  if (!match) throw Error('Invalid cell reference')
  let column = 0
  for (const letter of match[1]) column = column * 26 + letter.charCodeAt(0) - 64
  return [Number(match[2]) - 1, column - 1]
}

// Excel tints adjust HSL lightness, keeping hue and saturation fixed.
function tinted(rgb: string, tint: number) {
  const channels = [0, 2, 4].map(i => parseInt(rgb.slice(i, i + 2), 16) / 255)
  const light = (Math.max(...channels) + Math.min(...channels)) / 2
  const next = light + tint * (tint < 0 ? light : 1 - light)
  const scale = Math.min(next, 1 - next) / (Math.min(light, 1 - light) || 1)
  return '#' + channels.map(c => Math.round(255 * (next + (c - light) * scale)).toString(16).padStart(2, '0')).join('')
}

function styles(xml?: Document, theme?: Document) {
  const scheme = elements(theme, 'clrScheme')[0]
  const names = ['lt1', 'dk1', 'lt2', 'dk2', 'accent1', 'accent2', 'accent3', 'accent4', 'accent5', 'accent6', 'hlink', 'folHlink']
  const palette = names.map(name => {
    const entry = elements(scheme, name)[0]?.firstElementChild
    return entry?.getAttribute('lastClr') || entry?.getAttribute('val')
  })
  const indexed = elements(elements(xml, 'indexedColors')[0], 'rgbColor')
  // Default Excel indexed palette. Indices 8–15 repeat the first eight colors.
  const basic = '000000 ffffff ff0000 00ff00 0000ff ffff00 ff00ff 00ffff'.split(' ')
  const defaults = [...basic, ...basic, ...[
    '800000 008000 000080 808000 800080 008080 c0c0c0 808080',
    '9999ff 993366 ffffcc ccffff 660066 ff8080 0066cc ccccff',
    '000080 ff00ff ffff00 00ffff 800080 800000 008080 0000ff',
    '00ccff ccffff ccffcc ffff99 99ccff ff99cc cc99ff ffcc99',
    '3366ff 33cccc 99cc00 ffcc00 ff9900 ff6600 666699 969696',
    '003366 339966 003300 333300 993300 993366 333399 333333',
  ].join(' ').split(' ')]
  function color(el?: Element) {
    if (!el) return
    let value = el.getAttribute('rgb')
    if (el.hasAttribute('theme')) value = palette[Number(el.getAttribute('theme'))] ?? null
    if (el.hasAttribute('indexed')) {
      const i = Number(el.getAttribute('indexed'))
      value = indexed[i]?.getAttribute('rgb') ?? defaults[i]
    }
    const rgb = value?.slice(-6)
    const tint = Number(el.getAttribute('tint'))
    if (rgb && /^[a-f\d]{6}$/i.test(rgb) && Math.abs(tint) <= 1) return tinted(rgb, tint)
  }
  const fonts = elements(elements(xml, 'fonts')[0], 'font').map(font => color(elements(font, 'color')[0]))
  const fills = elements(elements(xml, 'fills')[0], 'fill').map(fill => {
    const pattern = elements(fill, 'patternFill')[0]
    if (pattern?.getAttribute('patternType') === 'solid') return color(elements(pattern, 'fgColor')[0])
  })
  return elements(elements(xml, 'cellXfs')[0], 'xf').map(xf => {
    const attrs: Colors = {}
    const fill = fills[Number(xf.getAttribute('fillId'))]
    const ink = fonts[Number(xf.getAttribute('fontId'))]
    if (fill && xf.getAttribute('applyFill') !== '0') attrs.cellFill = fill
    if (ink && ink !== fonts[0] && xf.getAttribute('applyFont') !== '0') attrs.cellInk = ink
    return attrs
  })
}

function applyLayout(sheet: Worksheet, xml: Document, formats: Colors[]) {
  const { data } = sheet
  if (!data.length) return
  let height = data.length
  let width = data[0].length
  const layout: Layout = new Map()
  const ranges = elements(xml, 'mergeCell').map(el => {
    const [start, end] = (el.getAttribute('ref') || '').split(':')
    const [top, left] = position(start)
    const [bottom, right] = position(end || start)
    if (top > bottom || left > right) throw Error('Invalid merge')
    height = Math.max(height, bottom + 1)
    width = Math.max(width, right + 1)
    return { top, left, bottom, right }
  })
  // Include visible fills even in empty trailing cells trimmed by the values reader.
  for (const cell of elements(xml, 'c')) {
    const attrs = formats[Number(cell.getAttribute('s'))]
    if (!attrs || (!attrs.cellFill && !attrs.cellInk) || !cell.hasAttribute('r')) continue
    const [y, x] = position(cell.getAttribute('r')!)
    if (attrs.cellFill) {
      height = Math.max(height, y + 1)
      width = Math.max(width, x + 1)
    }
    if (y < height && x < width) layout.set(y + ',' + x, attrs)
  }
  const issue = oversizedSheet(height, width)
  if (issue) {
    sheet.issue = issue
    return
  }
  while (data.length < height) data.push([])
  for (const row of data) while (row.length < width) row.push(null)
  for (const { top, left, bottom, right } of ranges) {
    for (let y = top; y <= bottom; y++) {
      for (let x = left; x <= right; x++) {
        const key = y + ',' + x
        const attrs = layout.get(key)
        if (attrs === null || attrs?.rowspan) {
          sheet.issue = 'This sheet contains overlapping merged cells.'
          return
        }
        layout.set(key, y === top && x === left
          ? { ...attrs, rowspan: bottom - top + 1, colspan: right - left + 1 } : null)
      }
    }
  }
  if (layout.size) sheet.layout = layout
}

// Resolve worksheet relationships by ID. Reordering tabs does not rename sheet files.
export function addLayouts(buffer: ArrayBuffer, sheets: Worksheet[]) {
  const files = unzipSync(new Uint8Array(buffer), {
    filter: file => /^xl\/(?:_rels\/workbook\.xml\.rels|(?:workbook|styles|theme\/[^/]+|worksheets\/[^/]+)\.xml)$/.test(file.name),
  })
  function xml(path?: string) {
    if (!path || !files[path]) return
    return new DOMParser().parseFromString(strFromU8(files[path]), 'application/xml')
  }
  const targets = new Map<string, string>()
  for (const rel of elements(xml('xl/_rels/workbook.xml.rels'), 'Relationship')) {
    const path = new URL(rel.getAttribute('Target')!, 'https://workbook.invalid/xl/').pathname.slice(1)
    targets.set(rel.getAttribute('Id')!, path)
    targets.set(rel.getAttribute('Type')!.split('/').pop()!, path)
  }
  const formats = styles(xml(targets.get('styles')), xml(targets.get('theme')))
  const tabs = elements(xml('xl/workbook.xml'), 'sheet')
  for (const sheet of sheets) {
    const tab = tabs.find(t => t.getAttribute('name') === sheet.sheet)
    const id = tab && Array.from(tab.attributes).find(a => a.localName === 'id')
    if (oversizedSheet(sheet.data.length, sheet.data[0]?.length ?? 0)) continue
    const worksheet = id && xml(targets.get(id.value))
    if (worksheet) applyLayout(sheet, worksheet, formats)
  }
  return sheets
}
