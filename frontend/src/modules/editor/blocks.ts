import { ReaderTable } from './readerTable'
import { RowHeight } from './tableSize'
import { ink, TableColors } from './tableColors'
import { TableKit } from "@tiptap/extension-table"
import CodeBlockLowlight from "@tiptap/extension-code-block-lowlight"
import { common, createLowlight } from "lowlight"
import { Extension, Mark, Node, type Editor } from '@tiptap/core'
import StarterKit from '@tiptap/starter-kit'
import { Color, TextStyle } from '@tiptap/extension-text-style'
import Highlight from '@tiptap/extension-highlight'
import { TaskItem, TaskList } from '@tiptap/extension-list'
import { PanelTopClose, Table2, List, ListOrdered, ListChecks, Quote, Minus, MessageSquare, SquareCode } from '@lucide/vue'

import BlurView from './BlurView.vue'
import { VueMarkViewRenderer, VueNodeViewRenderer } from '@tiptap/vue-3'
import CollapsibleView from './CollapsibleView.vue'

const Collapsible = Node.create<{ editing?: () => boolean }>({
  name: 'collapsible', group: 'block', content: 'block+', defining: true,
  addAttributes: () => ({ title: { default: '' } }),
  parseHTML: () => [{ tag: 'section[data-collapsible]' }],
  renderHTML: ({ HTMLAttributes }) => ['section', { ...HTMLAttributes, 'data-collapsible': '' }, 0],
  addNodeView: () => VueNodeViewRenderer(CollapsibleView),
})

const Blur = Mark.create({
  name: 'blur', inclusive: false, priority: 1100,
  parseHTML: () => [{ tag: 'span[data-blur]' }],
  renderHTML: () => ['span', { 'data-blur': '', role: 'button', tabindex: '0', 'aria-label': 'Reveal hidden text' }, 0],
})

const AdminBlur = Blur.extend({
  addMarkView: () => VueMarkViewRenderer(BlurView),
})

const Callout = Node.create({
  name: 'callout',
  group: 'block',
  content: 'block+',
  defining: true,
  parseHTML: () => [{ tag: 'div[data-callout]' }],
  addAttributes: () => ({
    color: { default: null, parseHTML: element => element.dataset.color ?? null },
  }),
  renderHTML({ node }) {
    const color = node.attrs.color
    if (!/^#[0-9a-f]{6}$/i.test(color)) return ['div', { 'data-callout': '' }, 0]
    const foreground = ink(color)
    return ['div', {
      'data-callout': '', 'data-color': color,
      style: `background-color: ${color}; color: ${foreground}; border-color: ${foreground}; --callout-ink: ${foreground}; --callout-bg: ${color}`,
    }, 0]
  },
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

/**
 * TipTap extensions shared by every editor and reader.
 * `editing` tells node views whether the page is in edit mode. With `publicOnly` (guest
 * reader) blurred text uses the plain mark; admins get BlurView, which can reveal it.
 */
export function blockExtensions(editing?: () => boolean, publicOnly = true) {
  return [
    Alignment,
    StarterKit.configure({ codeBlock: false, link: { openOnClick: 'whenNotEditable', defaultProtocol: 'https' } }),
    TextStyle, Color, Highlight, TaskItem, TaskList, Callout, publicOnly ? Blur : AdminBlur, Collapsible.configure({ editing }),
    TableKit.configure({ table: false }), ReaderTable, TableColors, RowHeight, CodeBlockLowlight.configure({ lowlight: createLowlight(common) }),
  ]
}

export const extensions = blockExtensions()

type Block = { type: string; label: string; icon: typeof List; insert: (editor: Editor) => void }

export const blocks: Block[] = [
  { type: 'table', icon: Table2, label: 'Table', insert: e => e.commands.insertTable({ rows: 3, cols: 3 }) },
  { type: 'codeBlock', icon: SquareCode, label: 'Code block', insert: e => e.commands.toggleCodeBlock() },
  { type: 'bulletList', icon: List, label: 'Bulleted list', insert: e => e.commands.toggleBulletList() },
  { type: 'orderedList', icon: ListOrdered, label: 'Numbered list', insert: e => e.commands.toggleOrderedList() },
  { type: 'taskList', icon: ListChecks, label: 'Checklist', insert: e => e.commands.toggleTaskList() },
  { type: 'blockquote', icon: Quote, label: 'Blockquote', insert: e => e.commands.toggleBlockquote() },
  { type: 'horizontalRule', icon: Minus, label: 'Horizontal rule', insert: e => e.commands.setHorizontalRule() },
  { type: 'collapsible', icon: PanelTopClose, label: 'Collapsible section', insert: e => e.commands.toggleWrap('collapsible') },
  { type: 'callout', icon: MessageSquare, label: 'Callout', insert: e => e.commands.toggleWrap('callout') },
]
