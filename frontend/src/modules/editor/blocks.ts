import { RowHeight } from './tableSize'
import { TableColors } from './tableColors'
import { TableKit } from "@tiptap/extension-table"
import CodeBlockLowlight from "@tiptap/extension-code-block-lowlight"
import { common, createLowlight } from "lowlight"
import { Extension, Node, type Editor } from '@tiptap/core'
import StarterKit from '@tiptap/starter-kit'
import { Color, TextStyle } from '@tiptap/extension-text-style'
import Highlight from '@tiptap/extension-highlight'
import { TaskItem, TaskList } from '@tiptap/extension-list'
import { Table2, List, ListOrdered, ListChecks, Quote, Minus, MessageSquare, SquareCode } from '@lucide/vue'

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
  TableKit, TableColors, RowHeight, CodeBlockLowlight.configure({ lowlight: createLowlight(common) }),
]

type Block = { type: string; label: string; icon: typeof List; insert: (editor: Editor) => void }

export const blocks: Block[] = [
  { type: 'table', icon: Table2, label: 'Table', insert: e => e.commands.insertTable({ rows: 3, cols: 3 }) },
  { type: 'codeBlock', icon: SquareCode, label: 'Code block', insert: e => e.commands.toggleCodeBlock() },
  { type: 'bulletList', icon: List, label: 'Bulleted list', insert: e => e.commands.toggleBulletList() },
  { type: 'orderedList', icon: ListOrdered, label: 'Numbered list', insert: e => e.commands.toggleOrderedList() },
  { type: 'taskList', icon: ListChecks, label: 'Checklist', insert: e => e.commands.toggleTaskList() },
  { type: 'blockquote', icon: Quote, label: 'Blockquote', insert: e => e.commands.toggleBlockquote() },
  { type: 'horizontalRule', icon: Minus, label: 'Horizontal rule', insert: e => e.commands.setHorizontalRule() },
  { type: 'callout', icon: MessageSquare, label: 'Callout', insert: e => e.commands.toggleWrap('callout') },
]
