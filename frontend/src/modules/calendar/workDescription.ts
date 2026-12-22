import type { JSONContent } from '@tiptap/core'

export type DescriptionBlock =
  | { type: 'ul'; items: string[] }
  | { type: 'ol'; start: number; items: string[] }
  | { type: 'p'; text: string }

/** Parses plain text with optional bullet (`- `, `• `, `* `) or numbered (`1. `, `1) `) lines. */
export function parseDescriptionBlocks(text: string): DescriptionBlock[] {
  const blocks: DescriptionBlock[] = []
  const lines = text.replace(/\r\n?/g, '\n').split('\n')

  for (const raw of lines) {
    const line = raw.trim()
    if (!line) continue

    const bullet = /^[-•*]\s+(.+)$/.exec(line)
    if (bullet) {
      const prev = blocks.at(-1)
      if (prev?.type === 'ul') prev.items.push(bullet[1])
      else blocks.push({ type: 'ul', items: [bullet[1]] })
      continue
    }

    const ordered = /^(\d+)[.)]\s+(.+)$/.exec(line)
    if (ordered) {
      const num = Number(ordered[1])
      const prev = blocks.at(-1)
      if (prev?.type === 'ol') prev.items.push(ordered[2])
      else blocks.push({ type: 'ol', start: num > 0 ? num : 1, items: [ordered[2]] })
      continue
    }

    blocks.push({ type: 'p', text: line })
  }
  return blocks
}

function paragraphNode(text: string): JSONContent {
  return text ? { type: 'paragraph', content: [{ type: 'text', text }] } : { type: 'paragraph' }
}

/** Converts stored work description text into a valid Tiptap document. */
export function parseDescriptionToDoc(text: string): JSONContent {
  const blocks = parseDescriptionBlocks(text)
  if (!blocks.length) return { type: 'doc', content: [{ type: 'paragraph' }] }
  return {
    type: 'doc',
    content: blocks.map<JSONContent>(block => {
      if (block.type === 'ul') {
        return {
          type: 'bulletList',
          content: block.items.map(item => ({ type: 'listItem', content: [paragraphNode(item)] })),
        }
      }
      if (block.type === 'ol') {
        return {
          type: 'orderedList',
          attrs: { start: block.start },
          content: block.items.map(item => ({ type: 'listItem', content: [paragraphNode(item)] })),
        }
      }
      return paragraphNode(block.text)
    }),
  }
}

function extractInlineText(node: JSONContent): string {
  if (node.type === 'text') return node.text ?? ''
  if (node.type === 'hardBreak') return '\n'
  if (!node.content?.length) return ''
  return node.content.map(extractInlineText).join('')
}

function collectNodeLines(node: JSONContent, lines: string[]) {
  if (node.type === 'bulletList') {
    for (const item of node.content ?? []) {
      collectListItemLines(item, '- ', lines)
    }
    return
  }
  if (node.type === 'orderedList') {
    const startAttr = Number(node.attrs?.start)
    let counter = Number.isInteger(startAttr) && startAttr > 0 ? startAttr : 1
    for (const item of node.content ?? []) {
      collectListItemLines(item, `${counter}. `, lines)
      counter++
    }
    return
  }
  if (node.type === 'paragraph') {
    const text = extractInlineText(node).trim()
    if (text) lines.push(text)
  }
}

function collectListItemLines(item: JSONContent, prefix: string, lines: string[]) {
  let prefixed = false
  for (const child of item.content ?? []) {
    if (child.type === 'paragraph') {
      const text = extractInlineText(child).trim()
      if (!text) continue
      if (!prefixed) {
        lines.push(prefix + text.replace(/\n+/g, ' '))
        prefixed = true
      } else {
        lines.push(text)
      }
    } else {
      collectNodeLines(child, lines)
    }
  }
}

/** Serializes a Tiptap document back to clean newline-separated plain/list text. */
export function serializeDocToDescription(doc: JSONContent): string {
  const lines: string[] = []
  for (const node of doc.content ?? []) {
    collectNodeLines(node, lines)
  }
  return lines.join('\n')
}
