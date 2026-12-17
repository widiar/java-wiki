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
