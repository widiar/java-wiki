import { insertAxis } from '../../src/modules/editor/tableInsert'
import { mount } from '@vue/test-utils'
import { Editor, EditorContent } from '@tiptap/vue-3'
import { h, nextTick } from 'vue'
import { expect, it, vi } from 'vitest'
import TableGaps from '../../src/modules/editor/TableGaps.vue'
import { extensions } from '../../src/modules/editor/blocks'
import { draftFiles } from '../../src/modules/editor/images'
import { newGraph } from '../../src/modules/cinematic-flow/graphModel'

it('inserts at the hovered table boundaries without overwriting cells', async () => {
  const editor = new Editor({ extensions, content: '<table><tbody><tr><td>A</td><td>B</td></tr><tr><td>C</td><td>D</td></tr></tbody></table>' })
  const view = mount(TableGaps, { props: { editor, enabled: true }, slots: { default: () => h(EditorContent, { editor }) } })
  await nextTick()
  const table = view.get('table')
  const move = (clientX: number, clientY: number) => table.trigger('pointermove', { clientX, clientY })
  vi.spyOn(table.element, 'getBoundingClientRect').mockReturnValue(new DOMRect(30, 30, 200, 100))
  view.findAll('tr').forEach((tr, i) => vi.spyOn(tr.element, 'getBoundingClientRect').mockReturnValue(new DOMRect(30, 30 + 50 * i, 200, 50)))
  view.findAll('col').forEach((col, i) => vi.spyOn(col.element, 'getBoundingClientRect').mockReturnValue(new DOMRect(30 + 100 * i, 30, 100, 100)))
  await move(120, 80)
  expect(view.find('.gap-add').exists()).toBe(false)
  await move(230, 30)
  expect(view.get('.gap-add').attributes('aria-label')).toBe('Append column')
  await move(30, 130)
  expect(view.get('.gap-add').attributes('aria-label')).toBe('Append row')
  await move(30, 80)
  await view.get('[aria-label="Insert row before row 2"]').trigger('click')
  await move(130, 30)
  await view.get('[aria-label="Insert column before column 2"]').trigger('click')
  expect(view.findAll('tr').map(row => row.findAll('td').map(c => c.text()))).toEqual([
    ['A', '', 'B'], ['', '', ''], ['C', '', 'D'],
  ])
  await view.setProps({ enabled: false })
  await move(30, 80)
  expect(view.findAll('.gap-add')).toHaveLength(0)
  view.unmount()
  editor.destroy()
})

it('creates diagram preview and graph IDs on LAN HTTP without randomUUID', () => {
  vi.stubGlobal('crypto', { getRandomValues: crypto.getRandomValues.bind(crypto) })
  try {
    const preview = draftFiles().add(new File(['png'], 'preview.png', { type: 'image/png' }))
    const node = newGraph().nodes[0]!.id
    const pattern = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/
    expect(preview.slice(6)).toMatch(pattern)
    expect(node).toMatch(pattern)
    expect(preview).not.toBe('draft-' + node)
  } finally { vi.unstubAllGlobals() }
})

it('keeps merged headers aligned when inserting a column and appending both axes', () => {
  const editor = new Editor({ extensions, content: '<table><tr><th colspan="2">Title</th></tr><tr><td>A</td><td>B</td></tr></table>' })
  const table = editor.view.dom.querySelector('table')!
  insertAxis(editor, table, false, 1)
  expect(table.rows[0].cells[0].colSpan).toBe(3)
  insertAxis(editor, table, false, 3)
  insertAxis(editor, table, true, 2)
  expect(table.rows).toHaveLength(3)
  expect(Array.from(table.rows[1].cells, cell => cell.textContent)).toEqual(['A', '', 'B', ''])
  expect(table.rows[2].cells).toHaveLength(4)
  editor.destroy()
})

async function editableTable() {
  const editor = new Editor({ extensions, editable: false, content: '<table><tr><td>A</td><td>B</td></tr><tr><td>C</td><td>D</td></tr></table>' })
  const view = mount(TableGaps, { props: { editor, enabled: true }, slots: { default: () => h(EditorContent, { editor }) } })
  await nextTick()
  editor.setEditable(true, false)
  return { editor, view }
}

it('keeps a multi-cell selection for context merge, unmerges and deletes the targeted axes', async () => {
  const { editor, view } = await editableTable()
  editor.commands.setCellSelection({ anchorCell: 2, headCell: 7 })
  const click = async (name: string) => {
    const action = view.findAll('.table-menu button').find(b => b.text() === name)
    expect(action, name).toBeDefined()
    await action!.trigger('click')
  }
  await view.get('td').trigger('contextmenu')
  await click('Merge cells')
  expect(view.get('td').attributes('colspan')).toBe('2')
  await view.get('td').trigger('contextmenu')
  await click('Unmerge cells')
  expect(view.findAll('td')).toHaveLength(4)
  await view.findAll('td')[3].trigger('contextmenu')
  await click('Delete column 2')
  expect(view.findAll('td').map(c => c.text())).toEqual(['AB', 'C'])
  await view.findAll('td')[1].trigger('contextmenu')
  await click('Delete row 2')
  expect(view.findAll('td')).toHaveLength(1)
  await view.get('td').trigger('contextmenu')
  expect(view.findAll('.table-menu button:disabled')).toHaveLength(2)
  view.unmount()
  editor.destroy()
})

it('resizes both axes after switching to edit and restores dimensions when reopened', async () => {
  const { editor, view } = await editableTable()
  const cell = view.get('td')
  vi.spyOn(view.get(".table-host > div").element, "setPointerCapture").mockImplementation(() => {})
  vi.spyOn(cell.element, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 100, 50))
  vi.spyOn(view.get('tr').element, 'getBoundingClientRect').mockReturnValue(new DOMRect(0, 0, 200, 50))
  view.findAll('col').forEach((col, i) => vi.spyOn(col.element, 'getBoundingClientRect').mockReturnValue(new DOMRect(i * 100, 0, 100, 100)))
  await cell.trigger('pointerdown', { button: 0, clientX: 60, clientY: 49 })
  await cell.trigger('pointerup', { clientX: 60, clientY: 89 })
  await cell.trigger('pointerdown', { button: 0, clientX: 99, clientY: 20 })
  await cell.trigger('pointerup', { clientX: 129, clientY: 20 })
  const reader = new Editor({ extensions, content: editor.getJSON(), editable: false })
  expect(reader.view.dom.querySelector('tr')?.style.height).toBe('90px')
  expect(reader.view.dom.querySelector('col')?.style.width).toBe('130px')
  expect(reader.view.dom.querySelectorAll('col')[1].style.width).toBe('100px')
  reader.destroy()
  view.unmount()
  editor.destroy()
})

it('deletes only the selected rows in the middle of a long table', async () => {
  const { editor, view } = await editableTable()
  editor.commands.setContent('<table>' + Array.from({ length: 120 }, (_, i) => '<tr><td>Row ' + (i + 1) + '</td></tr>').join('') + '</table>')
  const cells = view.findAll('td')
  const pos = (i: number) => editor.view.posAtDOM(cells[i].element, 0) - 1
  editor.commands.setCellSelection({ anchorCell: pos(79), headCell: pos(81) })
  await cells[80].trigger('contextmenu')
  await view.findAll('.table-menu button').find(b => b.text() === 'Delete rows 80–82')!.trigger('click')
  expect(view.findAll('td')).toHaveLength(117)
  expect(view.findAll('td')[79].text()).toBe('Row 83')
  view.unmount()
  editor.destroy()
})

it('colors the right-clicked cell, resets one color and supports undo', async () => {
  const { editor, view } = await editableTable()
  async function open() {
    await view.findAll('td')[3].trigger('contextmenu')
    await view.findAll('.table-menu button').find(b => b.text() === 'Cell colors')!.trigger('click')
  }
  await open()
  expect(view.get('.sample').text()).toBe('1 selected cell')
  await view.get('input[aria-label="Background"]').setValue('#224466')
  await view.get('input[aria-label="Text"]').setValue('#ffffff')
  await view.get('.cell-colors').trigger('submit')
  expect(view.findAll('[data-cell-fill="#224466"]').map(c => c.text())).toEqual(['D'])
  await open()
  await view.get('[aria-label="Reset Background"]').trigger('click')
  await view.get('.cell-colors').trigger('submit')
  expect(view.findAll('[data-cell-fill]')).toHaveLength(0)
  expect(view.findAll('[data-cell-ink="#ffffff"]')).toHaveLength(1)
  editor.commands.undo()
  expect(view.findAll('[data-cell-fill]')).toHaveLength(1)
  view.unmount()
  editor.destroy()
})
