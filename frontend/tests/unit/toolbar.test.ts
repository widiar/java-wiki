import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import { Editor } from '@tiptap/vue-3'
import { extensions } from '../../src/modules/editor/blocks'
import Toolbar from '../../src/modules/editor/Toolbar.vue'

function setup() {
  const editor = new Editor({ extensions, content: '<p>abc</p>' })
  editor.commands.selectAll()
  const view = mount(Toolbar, { props: { editor } })
  const button = (name: string) => view.get('[aria-label="' + name + '"]')
  return { editor, view, button }
}

it('exposes formatting as named icons that preserve selection', async () => {
  const { editor, view, button } = setup()
  expect(button('Bold').find('svg').exists()).toBe(true)
  await button('Bold').trigger('click')
  expect(editor.getHTML()).toContain('<strong>abc</strong>')
  expect(button('Italic').attributes('title')).toBe('Italic')
  view.unmount()
  editor.destroy()
})

it('undoes and redoes a draft without losing the selection', async () => {
  const { editor, view, button } = setup()
  expect(button('Undo').attributes('disabled')).toBeDefined()
  await button('Bold').trigger('click')
  await new Promise(resolve => requestAnimationFrame(() => resolve(true)))
  await button('Undo').trigger('click')
  expect(editor.getHTML()).toBe('<p>abc</p>')
  await new Promise(resolve => requestAnimationFrame(() => resolve(true)))
  await button('Redo').trigger('click')
  expect(editor.isActive('bold')).toBe(true)
  view.unmount()
  editor.destroy()
})
it('uses the same commands for icon and slash menu blocks', async () => {
  for (const [name, type] of [['Checklist', 'taskList'], ['Code block', 'codeBlock'], ['Callout', 'callout']]) {
    const { editor, view, button } = setup()
    await button(name).trigger('click')
    expect(editor.getJSON().content?.[0]?.type).toBe(type)
    view.unmount()
    editor.destroy()
  }
})

it('offers a picker and contextual table commands only inside a table', async () => {
  const { editor, view, button } = setup()
  expect(view.find('[aria-label="Add row"]').exists()).toBe(false)
  expect(view.get('input[type=file]').attributes('accept')).toContain('image/webp')
  await button('Table').trigger('click')
  expect(button('Add row').attributes('title')).toBe('Add row')
  await button('Add row').trigger('click')
  expect(editor.getJSON().content?.find(n => n.type === 'table')?.content).toHaveLength(4)
  await button('Delete row').trigger('click')
  expect(editor.view.dom.querySelectorAll('tr')).toHaveLength(3)
  await button('Delete column').trigger('click')
  expect(editor.view.dom.querySelector('tr')?.cells).toHaveLength(2)
  await button('Delete table').trigger('click')
  expect(editor.getHTML()).not.toContain('<table')
  view.unmount()
  editor.destroy()
})

it('merges adjacent cells without losing text and splits them again', async () => {
  const { editor, view, button } = setup()
  editor.commands.setContent('<table><tr><td>A</td><td>B</td></tr></table>')
  editor.commands.setCellSelection({ anchorCell: 2, headCell: 7 })
  await view.vm.$nextTick()
  await button('Merge cells').trigger('click')
  const merged = editor.view.dom.querySelector('td')!
  expect(merged.colSpan).toBe(2)
  expect(merged.textContent).toBe('AB')
  await button('Split cell').trigger('click')
  expect(editor.view.dom.querySelectorAll('td')).toHaveLength(2)
  view.unmount()
  editor.destroy()
})

it('applies independent table colors, persists them and resets only the selected color', async () => {
  const { editor, view, button } = setup()
  await button('Table').trigger('click')
  await button('Table colors').trigger('click')
  const colors = view.findAll('.color-row input')
  await colors[0].setValue('#102030')
  await colors[1].setValue('#ffffff')
  await colors[2].setValue('#ff0000')
  await view.get('.table-colors').trigger('submit')
  const reader = new Editor({ extensions, editable: false, content: editor.getJSON() })
  const table = reader.view.dom.querySelector('table')!
  expect(table.style.getPropertyValue('--table-header')).toBe('#102030')
  expect(table.style.getPropertyValue('--table-body')).toBe('#ffffff')
  expect(table.style.getPropertyValue('--table-border')).toBe('#ff0000')
  await button('Table colors').trigger('click')
  await button('Reset Body').trigger('click')
  await view.get('.table-colors').trigger('submit')
  expect(editor.getAttributes('table')).toMatchObject({ headerColor: '#102030', bodyColor: null, borderColor: '#ff0000' })
  reader.destroy()
  view.unmount()
  editor.destroy()
})

it('colors callouts, chooses contrasting ink and preserves blur when wrapping a section', async () => {
  const { editor, view, button } = setup()
  await button('Blur text').trigger('click')
  editor.commands.setTextSelection(2)
  await button('Callout').trigger('click')
  for (const [color, ink] of [['#001122', '#fff'], ['#fffafa', '#000']]) {
    await button('Callout color').setValue(color)
    const callout = editor.view.dom.querySelector<HTMLElement>('[data-callout]')!
    expect(callout.style.getPropertyValue('--callout-ink')).toBe(ink)
    expect(editor.getJSON().content?.[0]?.attrs?.color).toBe(color)
  }
  await button('Collapsible section').trigger('click')
  expect(editor.getHTML()).toContain('data-collapsible')
  expect(editor.getHTML()).toContain('data-blur')
  view.unmount()
  editor.destroy()
})

it('changes only selected fills from the toolbar without flattening mixed text colors', async () => {
  const { editor, view, button } = setup()
  editor.commands.setContent('<table><tr><td data-cell-ink="#123456">A</td><td>B</td></tr><tr><td data-cell-ink="#654321">C</td><td>D</td></tr></table>')
  editor.commands.setCellSelection({ anchorCell: 2, headCell: 14 })
  await view.vm.$nextTick()
  await button('Cell colors').trigger('click')
  expect(view.get('.cell-colors').text()).toContain('Mixed')
  await view.get('input[aria-label="Background"]').setValue('#efefef')
  await view.get('.cell-colors').trigger('submit')
  const reader = new Editor({ extensions, editable: false, content: editor.getJSON() })
  const cells = reader.view.dom.querySelectorAll<HTMLElement>('[data-cell-fill="#efefef"]')
  expect(Array.from(cells, c => c.dataset.cellInk)).toEqual(['#123456', '#654321'])
  reader.destroy()
  view.unmount()
  editor.destroy()
})

it('colors only the selected merged cell', async () => {
  const { editor, view, button } = setup()
  editor.commands.setContent('<table><tr><th>A</th><th>B</th></tr><tr><td colspan="2">Merged</td></tr><tr><td>C</td><td>D</td></tr></table>')
  editor.commands.setTextSelection(16)
  await view.vm.$nextTick()
  await button('Cell colors').trigger('click')
  await view.get('input[aria-label="Background"]').setValue('#112233')
  await view.get('.cell-colors').trigger('submit')
  const colored = editor.view.dom.querySelectorAll('[data-cell-fill]')
  expect(Array.from(colored, c => c.textContent)).toEqual(['Merged'])
  expect(colored[0].getAttribute('colspan')).toBe('2')
  view.unmount()
  editor.destroy()
})
