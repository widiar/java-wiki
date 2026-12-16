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
  await view.get('td').trigger('pointerover')
  await view.get('[aria-label="Insert row before row 2"]').trigger('click')
  await view.get('[aria-label="Insert column before column 2"]').trigger('click')
  expect(view.findAll('tr').map(row => row.findAll('td').map(c => c.text()))).toEqual([
    ['A', '', 'B'], ['', '', ''], ['C', '', 'D'],
  ])
  await view.setProps({ enabled: false })
  await view.get('td').trigger('pointerover')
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
