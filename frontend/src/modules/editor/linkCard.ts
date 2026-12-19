import { Node, type Editor } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import LinkCardView from './LinkCardView.vue'

export type CardLink = { label: string; url: string }
export type CardData = { title: string; description: string; links: CardLink[] }
export type CardActions = {
  enabled: () => boolean
  edit: (data: CardData, pos: number) => void
}

/** Inserts a link card; when the cursor is inside a card, the new one goes right after it (no nesting). */
export function insertCard(editor: Editor, attrs: CardData) {
  const card = { type: 'linkCard', attrs, content: [{ type: 'paragraph' }] }
  const { $from } = editor.state.selection
  for (let depth = $from.depth; depth > 0; depth--) {
    if ($from.node(depth).type.name === 'linkCard') {
      return editor.chain().focus().insertContentAt($from.after(depth), card).run()
    }
  }
  return editor.chain().focus().insertContent(card).run()
}

/**
 * Strict http(s) URL check, kept in step with the server's DocumentValidator.webLink: a host, no
 * credentials, no raw spaces or unsafe characters, no bad % escapes, no "_" in the host name.
 */
export function validCardUrl(value: string) {
  try {
    const url = new URL(value)
    return /^https?:\/\/[^/?#@]+(?:[/?#]|$)/i.test(value) &&
      !/[\s\\<>"{}|^`]|%(?![\da-f]{2})/i.test(value) && !url.username && !url.password &&
      !url.hostname.includes('_')
  } catch { return false }
}

/** Reads a pasted card from its `data-link-card` JSON; false rejects invalid input. */
function parseCard(element: HTMLElement) {
  try {
    const { title, description, links } = JSON.parse(element.dataset.linkCard ?? '')
    if (typeof title !== 'string' || !title.trim() || typeof description !== 'string' ||
        !Array.isArray(links) || !links.length || !links.every(link =>
          typeof link.label === 'string' && link.label.trim() && typeof link.url === 'string' && validCardUrl(link.url))) return false
    return { title, description, links: links.map(({ label, url }) => ({ label, url })) }
  } catch { return false }
}

export const LinkCard = Node.create<{ actions?: CardActions }>({
  name: 'linkCard', group: 'block', content: 'block+', defining: true, isolating: true,
  addAttributes: () => ({
    title: { default: '', rendered: false, parseHTML: () => null },
    description: { default: '', rendered: false, parseHTML: () => null },
    links: { default: [], rendered: false, parseHTML: () => null },
  }),
  parseHTML: () => [{ tag: 'div[data-link-card]', getAttrs: parseCard }],
  renderHTML: ({ node }) => ['div', { 'data-link-card': JSON.stringify(node.attrs) }, 0],
  addNodeView: () => VueNodeViewRenderer(LinkCardView),
})
