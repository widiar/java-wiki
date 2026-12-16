import { expect, it } from 'vitest'
import { Editor } from '@tiptap/core'
import { documentExtensions } from '../../src/modules/editor/document'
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
  ] }, { errorOnInvalidContent: true })
  b.commands.setContent(a.getJSON(), { errorOnInvalidContent: true })
  b.commands.insertContentAt({ from: 1, to: 6 }, 'Isi B')
  const html = b.getHTML()
  expect(html).toContain('Isi B')
  expect(html).not.toContain('Isi A')
  expect(html).toContain('/api/images/image-id')
  expect(html).toContain('/api/images/preview-id')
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
