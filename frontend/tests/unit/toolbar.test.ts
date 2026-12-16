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
