import type { Node } from '@tiptap/pm/model'
import { TableMap } from '@tiptap/pm/tables'

export type Sort = { column: number; direction: 1 | -1 }
export type Filters = Map<number, Set<string>>
type Cell = { node: Node; text: string; left: number }
type Row = { node: Node; cells: Cell[]; group: number }

// Never use a blurred value (or private node attributes) as a filter option or sort key.
function visibleText(cell: Node) {
  const parts: string[] = []
  cell.descendants(node => {
    if (node.isTextblock && parts.length) parts.push(' ')
    if (node.isText) parts.push(node.marks.some(m => m.type.name === 'blur') ? '••••' : node.text!)
    if (node.type.name === 'hardBreak') parts.push(' ')
  })
  return parts.join('').trim()
}

export function hasHeader(table: Node) {
  const first = table.firstChild
  return !!first?.childCount && first.children.every(cell => cell.type.name === 'tableHeader')
}

/** A shared Cell object represents every slot occupied by a merged cell. */
export function tableData(table: Node) {
  const { width, map } = TableMap.get(table)
  const cells = new Map<number, Cell>()
  // Index offsets in one pass instead of resolving every position from the table root.
  table.forEach((row, start) => row.forEach((node, offset) => {
    cells.set(start + 1 + offset, { node, text: visibleText(node), left: -1 })
  }))
  let group = 0
  const rows: Row[] = table.children.map((node, y) => {
    let linked = false
    const slots = Array.from({ length: width }, (_, x) => {
      const pos = map[y * width + x]
      if (y > 1 && map[(y - 1) * width + x] === pos) linked = true
      const cell = cells.get(pos)!
      if (cell.left === -1) cell.left = x
      return cell
    })
    if (!linked) group++
    return { node, cells: slots, group }
  })
  const header = rows.shift()!
  const labels = header.cells.map((cell, i) => {
    const label = cell.text || 'Column ' + (i + 1)
    return cell.node.attrs.colspan > 1 ? label + ' · ' + (i + 1) : label
  })
  return { table, header, labels, rows }
}
type Data = ReturnType<typeof tableData>

const collator = new Intl.Collator(undefined, { numeric: true, sensitivity: 'base' })
function key(text: string) {
  if (/^[+-]?(?:\d+\.?\d*|\.\d+)$/.test(text)) return Number(text)
  if (/^\d{1,3}(?:\.\d{1,3}){3}$/.test(text)) {
    const octets = text.split('.').map(Number)
    if (octets.every(n => n <= 255)) return octets.reduce((value, n) => value * 256 + n, 0)
  }
  const local = /^(\d{1,2})[/-](\d{1,2})[/-](\d{4})$/.exec(text)
  if (local) return Date.UTC(+local[3], +local[2] - 1, +local[1])
  if (/^\d{4}-\d\d-\d\d(?:T.*)?$/.test(text) && Number.isFinite(Date.parse(text))) return Date.parse(text)
  return text
}
export function compare(a: string, b: string) {
  const x = key(a), y = key(b)
  if (typeof x === 'number' && typeof y === 'number') return x - y
  if (typeof x !== typeof y) return typeof x === 'number' ? -1 : 1
  return collator.compare(a, b)
}

export function projectTable(data: Data, filters: Filters, query: string, sort: Sort | undefined, flat: boolean) {
  const needle = query.trim().toLowerCase()
  const active = Array.from(filters)
  const groups: Row[][] = []
  for (const row of data.rows) {
    if (needle && !row.cells.some(cell => cell.text.toLowerCase().includes(needle))) continue
    if (active.some(([i, values]) => !values.has(row.cells[i].text))) continue
    const prior = groups.at(-1)
    if (!flat && prior && prior[0].group === row.group) prior.push(row)
    else groups.push([row])
  }
  if (sort) {
    const value = (group: Row[]) => group[0].cells[sort.column].text
    groups.sort((a, b) => sort.direction * compare(value(a), value(b)))
  }
  const rows = [data.header, ...groups.flat()]
  // Re-anchor spans on the first surviving row. Keep the header separate from sorted data.
  const content = rows.map((row, y) => {
    const cells: Node[] = []
    row.cells.forEach((cell, x) => {
      const { node, left } = cell
      if (!flat && (x !== left || (y > 1 && rows[y - 1].cells[x] === cell))) return
      let rowspan = 1
      if (!flat && y) while (rows[y + rowspan]?.cells[x] === cell) rowspan++
      const colwidth = flat && node.attrs.colwidth ? [node.attrs.colwidth[x - left]] : node.attrs.colwidth
      const colspan = flat ? 1 : node.attrs.colspan
      cells.push(rowspan === node.attrs.rowspan && colspan === node.attrs.colspan
        ? node : node.type.create({ ...node.attrs, rowspan, colspan, colwidth }, node.content))
    })
    return row.node.type.create(row.node.attrs, cells)
  })
  return data.table.type.create({ ...data.table.attrs, interactive: false }, content)
}
