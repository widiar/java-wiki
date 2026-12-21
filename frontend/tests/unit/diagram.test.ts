import { nextTick } from "vue"
import Page from '../../src/modules/wiki/Page.vue'
import { flushPromises, mount } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import DiagramDialog from '../../src/modules/diagram/DiagramDialog.vue'

it('membatasi ekspor ke editor aktif dan mengabaikan pesan lintas origin', async () => {
  HTMLDialogElement.prototype.showModal = vi.fn()
  const view = mount(DiagramDialog, { props: { xml: '<mxfile/>' }, attachTo: document.body })
  expect(view.get('iframe').attributes('src')).toContain('lang=en')
  const source = view.get<HTMLIFrameElement>('iframe').element.contentWindow!
  const send = vi.spyOn(source, 'postMessage').mockImplementation(() => {})
  function init(origin: string, from: Window) {
    window.dispatchEvent(new MessageEvent('message', { origin, source: from, data: '{"event":"init"}' }))
  }
  init('https://external.invalid', source)
  init(location.origin, window)
  expect(send).not.toHaveBeenCalled()
  init(location.origin, source)
  expect(send).toHaveBeenCalledWith(JSON.stringify({ action: 'load', xml: '<mxfile/>' }), location.origin)
  await nextTick()
  await view.get('[data-apply]').trigger('click')
  expect(send).toHaveBeenLastCalledWith(JSON.stringify({ action: 'export', format: 'xml', requestId: 1 }), location.origin)
  expect(view.emitted('save')).toBeUndefined()
  view.unmount()
})

import { Editor, EditorContent } from '@tiptap/vue-3'
import { extensions } from '../../src/modules/editor/blocks'
import { draftFiles } from '../../src/modules/editor/images'
import { diagramPages, svgFile } from '../../src/modules/diagram/pages'

it('switches public preview tabs without XML or changing the document', async () => {
  const images = draftFiles()
  const pages = [{ name: 'Overview', id: 'first' }, { name: 'Details', id: 'second' }]
  const editor = new Editor({ extensions: [...extensions, images.diagram], editable: false,
    content: { type: 'doc', content: [{ type: 'diagram', attrs: { id: 'first', pages } }] } })
  const view = mount(EditorContent, { props: { editor } })
  await nextTick()
  await nextTick()
  const before = editor.getJSON()
  expect(view.get('img').attributes('src')).toBe('/api/images/first')
  await view.findAll('button')[1].trigger('click')
  expect(view.get('img').attributes('src')).toBe('/api/images/second')
  expect(view.get('img').attributes('alt')).toContain('Details')
  expect(editor.getJSON()).toEqual(before)
  expect(view.find('iframe').exists()).toBe(false)
  view.unmount()
  editor.destroy()
})

it('reads page names in order and includes every preview once', () => {
  const pages = diagramPages('<mxfile><diagram id="a" name="A &amp; B"/><diagram id="b"/></mxfile>')
  expect(pages.map(p => p.name)).toEqual(['A & B', 'Page 2'])
  const images = draftFiles()
  const previews = pages.map(p => ({ name: p.name, id: images.add(new File(['x'], p.name, { type: 'image/png' })) }))
  const data = images.prepare({ content: { type: 'diagram', attrs: { id: previews[0].id, pages: previews } } })
  expect(Array.from(data.keys())).toEqual(['page', ...previews.map(p => p.id)])
})

it('uploads just one preview per page, allowing mixed formats and omitting unused files', () => {
  const images = draftFiles()
  const png = new File(['png'], 'diagram.png', { type: 'image/png' })
  const svg = svgFile('<svg xmlns="http://www.w3.org/2000/svg"><text>Overview</text></svg>')
  const id = images.add(svg, true)
  const second = images.add(png, true)
  images.add(svg, true)
  const pages = [{ id, name: 'Overview' }, { id: second, name: 'Details' }]
  const data = images.prepare({ content: { type: 'diagram', attrs: { id, pages } } })
  expect(Array.from(data.keys())).toEqual(['page', id, second])
  expect(data.get(id)).toBe(svg)
  expect(data.get(second)).toBe(png)
  expect(() => images.add(svg)).toThrow()
  expect(() => svgFile('<svg xmlns="http://www.w3.org/2000/svg"><script/></svg>')).toThrow()
})

it('reserves viewer controls for reading and opens the original diagram in edit mode', async () => {
  HTMLDialogElement.prototype.showModal = vi.fn()
  const xml = '<mxfile/>'
  const content = JSON.stringify({ type: 'doc', content: [{ type: 'diagram', attrs: { id: 'preview', xml } }] })
  const view = mount(Page, { props: { page: { id: 1, title: 'Test', author: '', modified: '', content } } })
  await flushPromises()
  await view.get('[aria-label="Zoom in"]').trigger('click')
  expect(view.get('figure output').text()).toBe('125%')
  expect(view.find('iframe').exists()).toBe(false)
  await view.get('[data-edit]').trigger('click')
  expect(view.find('[aria-label="Zoom in"]').exists()).toBe(false)
  const editor = view.getComponent(EditorContent).props('editor')!
  const node = editor.state.doc.firstChild!
  const handled = editor.view.someProp('handleClickOn', fn =>
    fn(editor.view, 0, node, 0, new MouseEvent('click'), true))
  expect(handled).toBe(true)
  await nextTick()
  expect(view.getComponent(DiagramDialog).props('xml')).toBe(xml)
  view.unmount()
})
