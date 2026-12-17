import { addColumn, addRow, TableMap } from '@tiptap/pm/tables'
import type { Editor } from '@tiptap/vue-3'

// Use logical indices so a merged header doesn't hide a column boundary.
export function insertAxis(editor: Editor, element: HTMLTableElement, row: boolean, index: number) {
  if (!editor.isEditable || !editor.view.dom.contains(element)) return
  const tableStart = editor.view.posAtDOM(element, 0)
  const table = editor.state.doc.resolve(tableStart).parent
  if (table.type.name !== 'table') return
  const map = TableMap.get(table)
  if (index < 0 || index > (row ? map.height : map.width)) return
  const rect = { table, tableStart, map, left: 0, top: 0, right: map.width, bottom: map.height }
  const add = row ? addRow : addColumn
  editor.view.dispatch(add(editor.state.tr, rect, index))
  editor.view.focus()
}
