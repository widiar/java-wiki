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
