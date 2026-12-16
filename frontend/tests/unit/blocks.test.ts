import { expect, it } from 'vitest'
import { Editor } from '@tiptap/core'
import { blocks, extensions } from '../../src/modules/editor/blocks'

it('membuka kembali setiap blok terdaftar', () => {
  for (const block of blocks) {
    const editor = new Editor({ extensions, content: '<p>Isi</p>' })
    block.insert(editor)
    const json = editor.getJSON()
    expect(json.content?.some(item => item.type === block.type)).toBe(true)
    const reopened = new Editor({ extensions, content: json })
    expect(reopened.getJSON()).toEqual(json)
    reopened.destroy()
    editor.destroy()
  }
})

it('menyediakan tabel dan kode', () => {
  expect(blocks.map(b => b.type)).toEqual(expect.arrayContaining(['table', 'codeBlock']))
})

it('preserves paragraph and heading alignment after reloading JSON', () => {
  for (const textAlign of ['left','center','right','justify']) {
    const editor = new Editor({ extensions, content: '<p>abc</p><h1>head</h1>' })
    editor.commands.selectAll()
    editor.commands.updateAttributes('paragraph', { textAlign })
    editor.commands.updateAttributes('heading', { textAlign })
    editor.commands.setContent(editor.getJSON())
    const dom = new DOMParser().parseFromString(editor.getHTML(), 'text/html')
    expect(dom.querySelector('p')?.style.textAlign).toBe(textAlign)
    expect(dom.querySelector('h1')?.style.textAlign).toBe(textAlign)
    editor.destroy()
  }
})
