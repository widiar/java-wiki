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
