import { expect, it } from 'vitest'
import { draftFiles } from '../../src/modules/editor/images'

it('mengirim hanya gambar yang masih dipakai saat Simpan', () => {
  const draft = draftFiles()
  const file = new File(['data'], 'contoh.png', { type: 'image/png' })
  const kept = draft.add(file)
  draft.add(file)
  const form = draft.prepare({ content: { type: 'doc', content: [{ type: 'image', attrs: { id: kept } }] } })
  expect([...form.keys()]).toEqual(['page', kept])
  expect(form.get(kept)).toBe(file)
  draft.clear()
})

it('explains the upload size and supported types in English', () => {
  expect(() => draftFiles().add(new File([], 'bad', { type: 'text/plain' }))).toThrow(/PNG, JPEG or WebP/)
})

it('submits only live image and diagram references, never unrelated block IDs', () => {
  const drafts = draftFiles()
  const file = new File(['png'], 'preview.png', { type: 'image/png' })
  const original = drafts.add(file)
  const preview = drafts.add(file)
  const drawing = drafts.add(new File(['<svg/>'], 'drawing.svg', { type: 'image/svg+xml' }), true)
  const form = drafts.prepare({ content: { type: 'doc', content: [
    { type: 'paragraph', attrs: { id: original } },
    { type: 'diagram', attrs: { id: preview } },
    { type: 'image', attrs: { id: preview } },
    { type: 'excalidraw', attrs: { id: drawing, scene: '{}' } },
  ] } })
  expect([...form.keys()]).toEqual(['page', preview, drawing])
})
