import { mount } from "@vue/test-utils"
import ExcelDialog from "../../src/modules/editor/ExcelDialog.vue"
import { Editor } from '@tiptap/vue-3'
import { expect, it, vi } from 'vitest'
import { extensions } from '../../src/modules/editor/blocks'
import { insertSheet, pageSheets, sheetIssue, workbook, readWorkbook } from '../../src/modules/editor/excel'

it('round trips wiki tables as separate Excel sheets with literal text', async () => {
  const editor = new Editor({ extensions, content: '<p>Keep me</p>' })
  editor.commands.selectAll()
  expect(insertSheet(editor, [['ID', 'Notes'], ['001', 'A & B\n<C>'], ['=1+2', null]])).toBe(true)
  expect(insertSheet(editor, [[0, false, new Date('2026-01-02')]])).toBe(true)
  expect(editor.getText()).toContain('Keep me')
  const tables = pageSheets(editor.state.doc)
  expect(tables).toEqual([
    { sheet: 'Table 1', data: [['ID', 'Notes'], ['001', 'A & B\n<C>'], ['=1+2', '']] },
    { sheet: 'Table 2', data: [['0', 'false', '2026-01-02']] },
  ])
  const blob = await (await workbook(tables)).toBlob()
  const sheets = await readWorkbook(new File([blob], 'example.xlsx'))
  expect(sheets[0].data[1]).toEqual(['001', 'A & B\n<C>'])
  expect(sheets[0].data[2][0]).toBe('=1+2')
  expect(sheets[1]).toEqual(tables[1])
  editor.destroy()
})

it('rejects empty or oversized sheets and preserves merged cell positions', () => {
  expect(sheetIssue([])).toBeTruthy()
  expect(sheetIssue([[null, '']])).toBeTruthy()
  expect(sheetIssue([Array(10001).fill('a')])).toBeTruthy()
  const editor = new Editor({ extensions, content: '<table><tr><td colspan="2">Hello</td></tr><tr><td>A</td><td>B</td></tr></table>' })
  expect(pageSheets(editor.state.doc)[0].data).toEqual([['Hello', ''], ['A', 'B']])
  editor.destroy()
})

it('inserts only the chosen worksheet after an existing table and supports undo', async () => {
  const editor = new Editor({ extensions, content: '<table><tr><td>Existing</td></tr></table>' })
  const view = mount(ExcelDialog, { props: { editor, title: 'Test', editing: true } })
  const blob = await (await workbook([
    { sheet: 'Ignore', data: [['First']] },
    { sheet: 'Chosen', data: [['Second']] },
  ])).toBlob()
  const input = view.get('input')
  Object.defineProperty(input.element, 'files', { value: [new File([blob], 'Test.xlsx')] })
  await input.trigger('change')
  await vi.waitFor(() => expect(view.findAll('option')).toHaveLength(2))
  await view.get('select').setValue('1')
  await view.get('button.primary').trigger('click')
  expect(view.emitted('close')).toHaveLength(1)
  expect(pageSheets(editor.state.doc).map(s => s.data)).toEqual([[['Existing']], [['Second']]])
  editor.commands.undo()
  expect(pageSheets(editor.state.doc).map(s => s.data)).toEqual([[['Existing']]])
  view.unmount()
  editor.destroy()
})

it('imports colored merges and retains them when filtering and sorting', async () => {
  const { default: write } = await import('write-excel-file/browser')
  const { tableData, projectTable } = await import('../../src/modules/editor/tableData')
  const { draftFiles } = await import('../../src/modules/editor/images')
  const blob = await (await write([{ sheet: 'Servers', data: [
    ['Environment', 'CPU', 'Info'],
    [{ value: 'Prod', rowSpan: 2, textColor: '#ffcc00', backgroundColor: '#124578' }, 80, 'A'],
    [null, 20, 'B'],
    [{ value: 'Dev', columnSpan: 3, backgroundColor: '#abcdef' }, null, null],
  ] }])).toBlob()
  const [sheet] = await readWorkbook(new File([blob], 'merged.xlsx'))
  const editor = new Editor({ extensions })
  expect(insertSheet(editor, sheet.data, sheet.layout)).toBe(true)
  const form = draftFiles().prepare({ content: editor.getJSON() })
  const saved = await (form.get('page') as Blob).text()
  expect(saved).not.toContain('"cellFill":null')
  expect(saved).not.toContain('"cellInk":null')
  editor.commands.setContent(JSON.parse(saved).content)
  const cell = editor.view.dom.querySelector<HTMLTableCellElement>('td[rowspan="2"]')!
  expect(cell.style.backgroundColor).toBe('rgb(18, 69, 120)')
  expect(cell.style.color).toBe('rgb(255, 204, 0)')
  expect(editor.view.dom.querySelector('td[colspan="3"]')?.textContent).toBe('Dev')
  const table = editor.state.doc.children.find(node => node.type.name === 'table')!
  const filtered = projectTable(tableData(table), new Map([[0, new Set(['Prod'])]]), '', { column: 1, direction: 1 }, true)
  expect(filtered.childCount).toBe(3)
  expect(filtered.child(1).textContent).toBe('Prod20B')
  expect(filtered.child(1).child(0).attrs.cellFill).toBe('#124578')
  editor.destroy()
})

it('restores empty trailing rows and columns spanned by a merge', async () => {
  const { default: write } = await import('write-excel-file/browser')
  const blob = await (await write([{ sheet: 'Merged', data: [
    [{ value: 'All', rowSpan: 2, columnSpan: 2 }, null],
    [null, null],
  ] }])).toBlob()
  const [sheet] = await readWorkbook(new File([blob], 'edge.xlsx'))
  const editor = new Editor({ extensions })
  expect(insertSheet(editor, sheet.data, sheet.layout)).toBe(true)
  expect(pageSheets(editor.state.doc)[0].data).toEqual([['All', ''], ['', '']])
  expect(editor.view.dom.querySelectorAll('td')).toHaveLength(1)
  editor.destroy()
})

it('keeps the saved color metadata under 210 KB for 500 rows of 10 colored cells', async () => {
  const { default: write } = await import('write-excel-file/browser')
  const { draftFiles } = await import('../../src/modules/editor/images')
  const data = Array.from({ length: 500 }, (_, i) => Array.from({ length: 10 }, (_, j) => ({
    value: 'Server ' + i + '-' + j, backgroundColor: '#002255', textColor: '#ffff00',
  })))
  const blob = await (await write([{ sheet: 'Sample', data }])).toBlob()
  const [sheet] = await readWorkbook(new File([blob], 'sample.xlsx'))
  expect(sheet.layout?.size).toBe(5000)
  const editor = new Editor({ extensions })
  expect(insertSheet(editor, sheet.data, sheet.layout)).toBe(true)
  const form = draftFiles().prepare({ content: editor.getJSON() })
  const payload = await (form.get('page') as Blob).text()
  const plain = JSON.stringify(JSON.parse(payload), (k, v) => ['cellFill', 'cellInk'].includes(k) ? undefined : v)
  expect(payload.match(/"cellFill":"#002255"/g)).toHaveLength(5000)
  expect(payload.match(/"cellInk":"#ffff00"/g)).toHaveLength(5000)
  expect(payload.length - plain.length).toBeLessThan(210000)
  editor.destroy()
}, 15000)
