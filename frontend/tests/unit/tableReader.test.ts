import { flushPromises, mount } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import { Editor } from '@tiptap/vue-3'
import { TableMap } from '@tiptap/pm/tables'
import { extensions } from '../../src/modules/editor/blocks'
import { compare, projectTable, tableData } from '../../src/modules/editor/tableData'
import Page from '../../src/modules/wiki/Page.vue'
import Toolbar from '../../src/modules/editor/Toolbar.vue'

const html = `<table><tr><th>Env</th><th>Host</th><th>Status</th></tr>
  <tr><td rowspan="3"><strong>PROD</strong></td><td>Server-10</td><td>Active</td></tr>
  <tr><td>Server-2</td><td>Passive</td></tr>
  <tr><td>Server-1</td><td>Active</td></tr>
  <tr><td>UAT</td><td colspan="2">Maintenance</td></tr></table>`

it('reanchors merged cells after filtering, without changing the source', () => {
  const editor = new Editor({ extensions, content: html })
  const table = editor.state.doc.firstChild!
  const data = tableData(table)
  const passive = projectTable(data, new Map([[0,new Set(['PROD'])],[2,new Set(['Passive'])]]), '', undefined, false)
  expect(passive.childCount).toBe(2)
  expect(passive.child(1).textContent).toBe('PRODServer-2Passive')
  expect(passive.child(1).firstChild!.attrs.rowspan).toBe(1)
  expect(passive.child(1).firstChild!.firstChild!.firstChild!.marks[0].type.name).toBe('bold')
  const active = projectTable(data, new Map(), 'active', undefined, false)
  expect(active.child(1).firstChild!.attrs.rowspan).toBe(2)
  expect(TableMap.get(active).problems).toBeNull()
  for (const column of [1,2]) {
    const filtered = projectTable(data, new Map([[column, new Set(['Maintenance'])]]), '', undefined, false)
    expect(filtered.child(1).child(1).attrs.colspan).toBe(2)
  }
  const sorted = projectTable(data, new Map(), '', { column: 1, direction: 1 }, false)
  expect(sorted.child(1).textContent).toContain('UAT')
  expect(sorted.child(2).firstChild!.attrs.rowspan).toBe(3)
  const flat = projectTable(data, new Map(), 'prod', { column: 1, direction: 1 }, true)
  expect(flat.children.slice(1).map(r => r.child(1).textContent)).toEqual(['Server-1','Server-2','Server-10'])
  expect(flat.children.every(r => r.childCount === 3)).toBe(true)
  expect(table.child(1).firstChild!.attrs.rowspan).toBe(3)
  editor.destroy()
})

it('sorts IPs, numbers, dates and text naturally', () => {
  for (const [a,b] of [['10.1.2.9','10.1.2.100'], ['-10','-2'], ['2.5','10'], ['31/12/2024','01/01/2025'], ['2025-03-01','2026-01-01'], ['Host2','Host10']]) {
    expect(compare(a,b)).toBeLessThan(0)
  }
})

it('configures the active table, including a header column, in one action', async () => {
  const editor = new Editor({ extensions, content: '<table><tr><td>A</td><td>B</td></tr><tr><td>C</td><td>D</td></tr></table>' })
  editor.commands.setTextSelection(4)
  const view = mount(Toolbar, { props: { editor } })
  await view.get('[aria-label="Table settings"]').trigger('click')
  for (const checkbox of view.findAll('.table-settings input')) await checkbox.setValue(true)
  await view.get('.table-settings').trigger('submit')
  expect(editor.getAttributes('table')).toMatchObject({ interactive: true, stickyHeader: true })
  expect(editor.view.dom.querySelectorAll('th')).toHaveLength(3)
  expect(editor.view.dom.querySelector('.reader-table')).toBeNull()
  editor.commands.undo()
  expect(editor.view.dom.querySelectorAll('th')).toHaveLength(0)
  view.unmount()
  editor.destroy()
})

it('filters locally in read mode and restores every original row on edit', async () => {
  HTMLDialogElement.prototype.showModal = vi.fn(function(this: HTMLDialogElement) { this.open = true })
  HTMLDialogElement.prototype.close = vi.fn(function(this: HTMLDialogElement) { this.open = false })
  const editor = new Editor({ extensions, content: html })
  const doc = editor.getJSON()
  Object.assign(doc.content![0].attrs!, { interactive:true, stickyHeader:true })
  editor.destroy()
  const view = mount(Page, { props: { page: { id: 1, title: 'Test', author: '', modified: '', content: JSON.stringify(doc) } } })
  await flushPromises()
  expect(view.findAll('.column-filter')).toHaveLength(3)
  await view.get('[aria-label="Filter and sort Status"]').trigger('click')
  await view.get('.column-dialog label input').setValue(false)
  await view.get('.options input[value="Passive"]').setValue(true)
  await view.get('.column-dialog .primary').trigger('click')
  expect(view.findAll('tr')).toHaveLength(2)
  expect(view.get('td').text()).toBe('PROD')
  await view.get('[aria-label="Search table"]').setValue('missing')
  expect(view.text()).toContain('No matching rows')
  await view.get('[aria-label="Reset table"]').trigger('click')
  expect(view.findAll('tr')).toHaveLength(5)
  await view.get('[aria-label="Search table"]').setValue('Passive')
  await view.get('[data-edit]').trigger('click')
  await flushPromises()
  expect(view.find('.data-table').exists()).toBe(false)
  expect(view.findAll('tr')).toHaveLength(5)
  expect(view.get('td').attributes('rowspan')).toBe('3')
  view.unmount()
})

it('keeps overlapping merges together across a filtered-out connecting row', () => {
  const editor = new Editor({ extensions, content: `<table>
    <tr><th colspan="2">Group</th><th>State</th></tr>
    <tr><td rowspan="2">West</td><td>A</td><td>keep</td></tr>
    <tr><td rowspan="2">B</td><td>hide</td></tr>
    <tr><td>East</td><td>keep</td></tr>
    <tr><td colspan="2">North</td><td>keep</td></tr></table>` })
  const data = tableData(editor.state.doc.firstChild!)
  expect(data.labels).toEqual(['Group · 1', 'Group · 2', 'State'])
  const result = projectTable(data, new Map(), 'keep', { column: 0, direction: 1 }, false)
  expect(result.children.slice(1).map(r => r.textContent)).toEqual(['Northkeep','WestAkeep','EastBkeep'])
  expect(TableMap.get(result).problems).toBeNull()
  const flat = projectTable(data, new Map(), 'keep', { column: 0, direction: 1 }, true)
  expect(flat.children.slice(1).map(r => r.textContent)).toEqual(['EastBkeep','NorthNorthkeep','WestAkeep'])
  expect(TableMap.get(flat).problems).toBeNull()
  editor.destroy()
})

it('does not reveal blurred text through search or option labels', () => {
  const editor = new Editor({ extensions, content: '<table><tr><th>Code</th></tr><tr><td><span data-blur>private-code</span></td></tr></table>' })
  const data = tableData(editor.state.doc.firstChild!)
  expect(data.rows[0].cells[0].text).not.toContain('private-code')
  expect(projectTable(data, new Map(), 'private-code', undefined, false).childCount).toBe(1)
  editor.destroy()
})

it('remembers each resized table in this browser until it is reset', async () => {
  const editor = new Editor({ extensions, content: html + html })
  const doc = editor.getJSON()
  for (const node of doc.content!) if (node.type === 'table') node.attrs!.interactive = true
  editor.destroy()
  const open = async () => {
    const view = mount(Page, { props: { page: { id: 1, title: 'Test', author: '', modified: '', content: JSON.stringify(doc) } } })
    await flushPromises()
    return { view, tables: view.findAll<HTMLElement>('.data-table') }
  }
  let { view, tables } = await open()
  expect(tables).toHaveLength(2)
  Object.assign(tables[1].element.style, { width: '900px', height: '700px' })
  await flushPromises()
  view.unmount();
  ({ view, tables } = await open())
  expect(tables[0].element.style.height).toBe('')
  expect(tables[1].element.style.width).toBe('900px')
  expect(tables[1].element.style.height).toBe('700px')
  await tables[1].get('[aria-label="Reset table"]').trigger('click')
  await flushPromises()
  view.unmount();
  ({ view, tables } = await open())
  expect(tables[1].element.style.height).toBe('')
  view.unmount()
})
