import { expect, it } from 'vitest'
import { Editor } from '@tiptap/core'
import { documentExtensions } from '../../src/modules/editor/document'
import { draftFiles } from '../../src/modules/editor/images'

it('saves only the stable graph reference in the wiki document', () => {
  const editor = new Editor({ extensions: documentExtensions(draftFiles()) })
  expect(editor.commands.insertContent({ type: 'graph', attrs: { id: 31, definition: 'do not copy' } })).toBe(true)
  const doc = editor.getJSON()
  expect(doc.content?.find(node => node.type === 'graph')?.attrs).toEqual({ id: 31 })
  editor.commands.setContent(doc)
  expect(editor.getJSON()).toEqual(doc)
  editor.destroy()
})
