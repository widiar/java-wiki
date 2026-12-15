import { Node, type Editor } from '@tiptap/core'
import StarterKit from '@tiptap/starter-kit'
import { Color, TextStyle } from '@tiptap/extension-text-style'
import Highlight from '@tiptap/extension-highlight'
import { TaskItem, TaskList } from '@tiptap/extension-list'

const Callout = Node.create({
  name: 'callout',
  group: 'block',
  content: 'block+',
  defining: true,
  parseHTML: () => [{ tag: 'div[data-callout]' }],
  renderHTML: () => ['div', { 'data-callout': '' }, 0],
})

export const extensions = [
  StarterKit.configure({ link: { openOnClick: 'whenNotEditable', defaultProtocol: 'https' } }),
  TextStyle, Color, Highlight, TaskItem, TaskList, Callout,
]

type Block = { type: string; label: string; insert: (editor: Editor) => void }

export const blocks: Block[] = [
  { type: 'bulletList', label: 'Daftar', insert: e => e.commands.toggleBulletList() },
  { type: 'orderedList', label: 'Daftar bernomor', insert: e => e.commands.toggleOrderedList() },
  { type: 'taskList', label: 'Daftar tugas', insert: e => e.commands.toggleTaskList() },
  { type: 'blockquote', label: 'Kutipan', insert: e => e.commands.toggleBlockquote() },
  { type: 'horizontalRule', label: 'Pemisah', insert: e => e.commands.setHorizontalRule() },
  { type: 'callout', label: 'Informasi', insert: e => e.commands.toggleWrap('callout') },
]
