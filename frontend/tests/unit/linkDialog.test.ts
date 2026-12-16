import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import { Editor } from '@tiptap/vue-3'
import { extensions } from '../../src/modules/editor/blocks'
import Toolbar from '../../src/modules/editor/Toolbar.vue'

it('keeps selection across invalid or cancelled link edits and applies valid links', async () => {
  const editor = new Editor({ extensions, content: '<p>hello</p>' })
  editor.commands.selectAll()
  const view = mount(Toolbar, { props: { editor } })
  const open = () => view.get('[aria-label="Link"]').trigger('click')
  await open()
  await view.get('dialog input').setValue('no')
  await view.get('dialog form').trigger('submit')
  expect(view.get('[role=alert]').text()).toContain('HTTP')
  await view.get('dialog').trigger('cancel')
  expect(editor.getHTML()).toBe('<p>hello</p>')
  await open()
  await view.get('dialog input').setValue('https://example.org')
  await view.get('dialog form').trigger('submit')
  expect(editor.getAttributes('link').href).toBe('https://example.org')
  await open()
  await view.get('dialog input').setValue('')
  await view.get('dialog form').trigger('submit')
  expect(editor.getHTML()).toBe('<p>hello</p>')
  view.unmount()
  editor.destroy()
})
