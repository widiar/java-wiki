import { TableKit } from "@tiptap/extension-table"
import CodeBlockLowlight from "@tiptap/extension-code-block-lowlight"
import { common, createLowlight } from "lowlight"
import { Extension, Node, type Editor } from '@tiptap/core'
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

const Alignment = Extension.create({
  name: 'alignment',
  addGlobalAttributes() {
    const valid = (value: string) => ['left', 'center', 'right', 'justify'].includes(value)
    return [{
      types: ['heading', 'paragraph'],
      attributes: { textAlign: {
        default: null,
        parseHTML: element => valid(element.style.textAlign) ? element.style.textAlign : null,
        renderHTML: attrs => valid(attrs.textAlign) ? { style: 'text-align: ' + attrs.textAlign } : {},
      } },
    }]
  },
})

export const extensions = [
  Alignment,
  StarterKit.configure({ codeBlock: false, link: { openOnClick: 'whenNotEditable', defaultProtocol: 'https' } }),
  TextStyle, Color, Highlight, TaskItem, TaskList, Callout,
  TableKit, CodeBlockLowlight.configure({ lowlight: createLowlight(common) }),
]

type Block = { type: string; label: string; insert: (editor: Editor) => void }

export const blocks: Block[] = [
  { type: 'table', label: 'Table', insert: e => e.commands.insertTable({ rows: 3, cols: 3 }) },
  { type: 'codeBlock', label: 'Code block', insert: e => e.commands.toggleCodeBlock() },
  { type: 'bulletList', label: 'Bulleted list', insert: e => e.commands.toggleBulletList() },
  { type: 'orderedList', label: 'Numbered list', insert: e => e.commands.toggleOrderedList() },
  { type: 'taskList', label: 'Checklist', insert: e => e.commands.toggleTaskList() },
  { type: 'blockquote', label: 'Blockquote', insert: e => e.commands.toggleBlockquote() },
  { type: 'horizontalRule', label: 'Horizontal rule', insert: e => e.commands.setHorizontalRule() },
  { type: 'callout', label: 'Callout', insert: e => e.commands.toggleWrap('callout') },
]
