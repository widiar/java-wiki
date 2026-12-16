import { mount, flushPromises } from '@vue/test-utils'
import type { Editor } from '@tiptap/core'
import { expect, it, vi } from 'vitest'
import Page from '../../src/modules/wiki/Page.vue'

vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))
// jsdom has no layout; ProseMirror scrolls the selection into view on focus.
const rect = () => ({ left: 0, right: 0, top: 0, bottom: 0, width: 0, height: 0, x: 0, y: 0, toJSON() {} }) as DOMRect
Object.assign(Range.prototype, { getClientRects: () => [] as unknown as DOMRectList, getBoundingClientRect: rect })
Object.assign(Text.prototype, { getClientRects: () => [] as unknown as DOMRectList })
const page = { id: 1, title: 'Slash', content: '{"type":"doc","content":[{"type":"paragraph"}]}', author: 'A', modified: '2026-01-01T00:00:00Z' }

it('suggests commands when typing a slash and replaces the query with the chosen block', async () => {
  const view = mount(Page, { props: { page }, attachTo: document.body })
  await flushPromises()
  await view.get('[data-edit]').trigger('click')
  const editor = (view.get('.tiptap').element as HTMLElement & { editor: Editor }).editor
  editor.chain().focus().insertContent('/').run()
  await flushPromises()
  expect(view.findAll('.slash-menu [role=option]').length).toBeGreaterThan(5)
  editor.commands.insertContent('check')
  await flushPromises()
  expect(view.findAll('.slash-menu [role=option]').map(o => o.text())).toEqual(['Checklist'])
  await view.get('.slash-menu [role=option]').trigger('mousedown')
  expect(editor.getJSON().content?.[0]?.type).toBe('taskList')
  expect(editor.getText()).not.toContain('/check')
  expect(view.find('.slash-menu').exists()).toBe(false)
  editor.commands.insertContent(' /zzz')
  await flushPromises()
  expect(view.find('.slash-menu').exists()).toBe(false)
  view.unmount()
})
