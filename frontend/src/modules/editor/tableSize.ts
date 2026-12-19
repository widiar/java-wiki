import { Extension } from '@tiptap/core'
import { TableMap } from '@tiptap/pm/tables'
import type { Editor } from '@tiptap/vue-3'

export const RowHeight = Extension.create({
  name: 'rowHeight',
  addGlobalAttributes() {
    return [{ types: ['tableRow'], attributes: {
      rowHeight: {
        default: null,
        parseHTML: el => Number(el.getAttribute('data-row-height')) || null,
        renderHTML: ({ rowHeight }) => Number.isInteger(rowHeight) && rowHeight > 0
          ? { 'data-row-height': rowHeight, style: 'height:' + rowHeight + 'px' } : {},
      },
    } }]
  },
})

/**
 * Finds the table divider under the mouse (within 4 px of a cell border).
 * Returns the column index (from the <colgroup>) or the row index whose bottom edge is hit;
 * undefined when the pointer is not on a divider. The table's outer left/top borders are ignored.
 */
export function edge(event: MouseEvent) {
  const cell = event.target instanceof Element ? event.target.closest('td,th') : null
  if (!(cell instanceof HTMLTableCellElement)) return
  const box = cell.getBoundingClientRect()
  const table = cell.closest('table')!
  const bounds = table.getBoundingClientRect()
  const x = event.clientX
  const y = event.clientY
  if (Math.abs(x - box.right) <= 4 || (box.left > bounds.left + 4 && Math.abs(x - box.left) <= 4)) {
    const cols = Array.from(table.querySelectorAll<HTMLTableColElement>(':scope > colgroup > col'))
    const index = cols.findIndex(col => Math.abs(col.getBoundingClientRect().right - x) <= 5)
    if (index >= 0) return { table, index, cols, row: false }
  }
  if (Math.abs(y - box.bottom) <= 4 || (box.top > bounds.top + 4 && Math.abs(y - box.top) <= 4)) {
    const index = (cell.parentElement as HTMLTableRowElement).rowIndex + (Math.abs(y - box.bottom) <= 4 ? cell.rowSpan - 1 : -1)
    if (table.rows[index]) return { table, index, cols: [], row: true }
  }
}

/** Applies a drag result from `edge`: sets the row height, or rewrites the column widths. */
export function resize(editor: Editor, hit: NonNullable<ReturnType<typeof edge>>, size: number) {
  const { table, row, index, cols } = hit
  if (!editor.isEditable || !editor.view.dom.contains(table)) return
  const tr = editor.state.tr
  if (row) {
    tr.setNodeAttribute(editor.view.posAtDOM(table.rows[index], 0) - 1, 'rowHeight', size)
  } else {
    const start = editor.view.posAtDOM(table, 0)
    const node = tr.doc.resolve(start).parent
    const map = TableMap.get(node)
    // Freeze the other rendered widths so dragging one divider doesn't redistribute them.
    const widths = cols.map((col, i) => i === index ? size : Math.max(25, Math.round(col.getBoundingClientRect().width)))
    const seen = new Set<number>()
    map.map.forEach((offset, i) => {
      if (seen.has(offset)) return
      seen.add(offset)
      const cell = node.nodeAt(offset)!
      const left = i % map.width
      const next = widths.slice(left, left + cell.attrs.colspan)
      if (next.some((w, j) => w !== cell.attrs.colwidth?.[j])) tr.setNodeAttribute(start + offset, 'colwidth', next)
    })
  }
  editor.view.dispatch(tr)
}
