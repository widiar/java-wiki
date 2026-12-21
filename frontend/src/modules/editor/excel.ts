import type { JSONContent } from '@tiptap/core'
import type { Editor } from '@tiptap/vue-3'
import type { Node } from '@tiptap/pm/model'
import { TableMap } from '@tiptap/pm/tables'
import type { Layout } from './excelLayout'
import type { SheetData } from 'read-excel-file/browser'

function cellText(value: SheetData[number][number]) {
  if (value instanceof Date) return value.toISOString().replace(/T00:00:00\.000Z$/, '')
  return String(value ?? '')
}

export function oversizedSheet(rows: number, columns: number) {
  return rows * columns > 10000 ? 'Choose a smaller sheet (up to 10,000 cells).' : ''
}

export function sheetIssue(data: SheetData) {
  if (!data.some(row => row.some(v => v != null && v !== ''))) return 'This sheet is empty.'
  return oversizedSheet(data.length, data[0].length)
}

/** Inserts spreadsheet rows as a table; multi-line cells become several paragraphs. */
export function insertSheet(editor: Editor, data: SheetData, layout?: Layout) {
  if (!editor.isEditable || sheetIssue(data)) return false
  const table: JSONContent = {
    type: 'table',
    content: data.map((row, y) => ({
      type: 'tableRow',
      content: row.flatMap((value, x) => {
        const attrs = layout?.get(y + ',' + x)
        if (attrs === null) return []
        return [{
          type: 'tableCell', attrs,
          content: cellText(value).split(/\r\n?|\n/).map(text => ({
            type: 'paragraph', content: text ? [{ type: 'text', text }] : [],
          })),
        }]
      }),
    })),
  }
  // Never replace selected text or create a table inside an existing table.
  const { $to } = editor.state.selection
  const pos = $to.depth && !$to.node(1).isTextblock ? $to.after(1) : $to.pos
  return editor.commands.insertContentAt(pos, table)
}

/**
 * One sheet per table in the page. A merged cell's text goes to its top-left slot only; the
 * other slots it covers stay empty.
 */
export function pageSheets(doc: Node) {
  const sheets: { sheet: string; data: string[][] }[] = []
  doc.descendants(node => {
    if (node.type.name !== 'table') return
    const { width, height, map } = TableMap.get(node)
    const seen = new Set<number>()
    const data = Array.from({ length: height }, (_, y) =>
      Array.from({ length: width }, (_, x) => {
        const pos = map[y * width + x]
        if (seen.has(pos)) return ''
        seen.add(pos)
        const cell = node.nodeAt(pos)!
        return cell.textBetween(0, cell.content.size, '\n', leaf => leaf.type.name === 'hardBreak' ? '\n' : '')
      }))
    sheets.push({ sheet: 'Table ' + (sheets.length + 1), data })
  })
  return sheets
}

export async function readWorkbook(file: File) {
  const { default: read } = await import('read-excel-file/browser')
  const { addLayouts } = await import('./excelLayout')
  const buffer = await file.arrayBuffer()
  return addLayouts(buffer, await read(buffer, { trim: false, worker: false }))
}

export async function workbook(sheets: ReturnType<typeof pageSheets>) {
  const { default: write } = await import('write-excel-file/browser')
  return write(sheets)
}
