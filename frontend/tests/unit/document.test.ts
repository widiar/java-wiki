import { expect, it } from 'vitest'
import { Editor } from '@tiptap/core'
import { documentExtensions } from '../../src/modules/editor/document'
import { insertCard } from '../../src/modules/editor/linkCard'
import { draftFiles } from '../../src/modules/editor/images'

it('mempertahankan teks, gambar, tautan dan diagram ketika dibuka ulang', () => {
  const make = () => new Editor({ extensions: documentExtensions(draftFiles()) })
  const a = make()
  const b = make()
  a.commands.setContent({ type: 'doc', content: [
    { type: 'paragraph', content: [{ type: 'text', text: 'Isi A' }] },
    { type: 'image', attrs: { id: 'image-id' } },
    { type: 'teamsLink', attrs: { url: 'https://tim.sharepoint.com/file?x=1', label: 'File' } },
    { type: 'diagram', attrs: { id: 'preview-id', xml: '<mxfile/>' } },
    { type: 'excalidraw', attrs: { id: 'drawing-id', scene: '{"type":"excalidraw"}' } },
  ] }, { errorOnInvalidContent: true })
  b.commands.setContent(a.getJSON(), { errorOnInvalidContent: true })
  b.commands.insertContentAt({ from: 1, to: 6 }, 'Isi B')
  const html = b.getHTML()
  expect(html).toContain('Isi B')
  expect(html).not.toContain('Isi A')
  expect(html).toContain('/api/images/image-id')
  expect(html).toContain('/api/images/preview-id')
  expect(html).toContain('/api/images/drawing-id')
  expect(b.getJSON().content?.find(node => node.type === 'excalidraw')?.attrs?.scene).toBe('{"type":"excalidraw"}')
  expect(html).toContain('https://tim.sharepoint.com/file?x=1')
  expect(JSON.stringify(b.getJSON())).toContain('<mxfile/>')
  a.destroy()
  b.destroy()
})

import { insertionActions } from '../../src/modules/editor/document'
it('offers only installed insertion actions', () => {
  const handlers = { teams: () => {}, diagram: () => {} }
  expect(insertionActions(handlers).map(a => a.label)).toEqual(['Teams link', 'Draw.io'])
  expect(insertionActions({ ...handlers, graph: () => {} }).at(-1)?.label).toBe('Cinematic Flow')
})

it('keeps link card buttons and formatted details across paste and public reading', () => {
  const editor = new Editor({ extensions: documentExtensions(draftFiles()) })
  const reader = new Editor({ extensions: documentExtensions(draftFiles(), true), editable: false })
  const attrs = { title: 'OCP', description: 'Deploy', links: [
    { label: 'DEV', url: 'https://dev.example.org' }, { label: 'UAT', url: 'http://uat.example.org' },
  ] }
  editor.commands.setContent({ type: 'doc', content: [{ type: 'linkCard', attrs, content: [
    { type: 'paragraph', content: [{ type: 'text', text: 'VPN', marks: [{ type: 'bold' }] }] },
  ] }] })
  reader.commands.setContent(editor.getHTML())
  expect(reader.getJSON().content?.[0]).toEqual(editor.getJSON().content?.[0])
  reader.commands.setContent(editor.getHTML().replace('http://uat.example.org', 'javascript:alert(1)'))
  expect(reader.getJSON().content?.[0]?.type).not.toBe('linkCard')
  editor.destroy()
  reader.destroy()
})

it('inserts consecutive cards as siblings even while editing details', () => {
  const editor = new Editor({ extensions: documentExtensions(draftFiles()) })
  const attrs = { title: 'OCP', description: '', links: [{ label: 'DEV', url: 'https://dev.example.org' }] }
  insertCard(editor, attrs)
  editor.commands.insertContent('VPN')
  insertCard(editor, { ...attrs, title: 'Kibana' })
  expect(editor.state.doc.child(0).textContent).toBe('VPN')
  expect(editor.state.doc.child(1).attrs.title).toBe('Kibana')
  editor.destroy()
})
