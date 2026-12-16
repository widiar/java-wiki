import { Editor } from '@tiptap/core'
import { expect, it } from 'vitest'
import { extensions } from '../../src/modules/editor/blocks'
import { filterCommands, slashQuery } from '../../src/modules/editor/slash'

function at(text: string) {
  const editor = new Editor({ extensions, content: `<p>${text}</p>` })
  editor.commands.setTextSelection(text.length + 1)
  const result = slashQuery(editor.state)
  editor.destroy()
  return result
}

it('opens on a slash at line start or after a space, never inside words or code', () => {
  expect(at('/')).toEqual({ from: 1, to: 2, query: '' })
  expect(at('Note /Tab')).toEqual({ from: 6, to: 10, query: 'tab' })
  expect(at('and/or')).toBeNull()
  expect(at('/a b')).toBeNull()
  const editor = new Editor({ extensions, content: '<pre><code>/x</code></pre>' })
  editor.commands.setTextSelection(3)
  expect(slashQuery(editor.state)).toBeNull()
  editor.destroy()
})

it('filters commands by any word prefix', () => {
  const items = [{ label: 'Table' }, { label: 'Code block' }, { label: 'Draw.io' }, { label: 'Heading 1' }]
  expect(filterCommands(items, 'bl').map(i => i.label)).toEqual(['Code block'])
  expect(filterCommands(items, 'draw').map(i => i.label)).toEqual(['Draw.io'])
  expect(filterCommands(items, '')).toHaveLength(4)
})
