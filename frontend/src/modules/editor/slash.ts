import type { EditorState } from '@tiptap/pm/state'

/** The "/query" typed right before the cursor at a line start or after a space, or null. */
export function slashQuery(state: EditorState): { from: number; to: number; query: string } | null {
  const { $from, empty } = state.selection
  if (!empty || $from.parent.type.spec.code) return null
  const before = $from.parent.textBetween(0, $from.parentOffset, undefined, '￼')
  const match = /(?:^|\s)\/([\w-]{0,20})$/.exec(before)
  if (!match) return null
  return { from: $from.pos - match[1]!.length - 1, to: $from.pos, query: match[1]!.toLowerCase() }
}

export function filterCommands<T extends { label: string }>(items: readonly T[], query: string) {
  const words = query.toLowerCase()
  return items.filter(item => item.label.toLowerCase().split(/[\s.]+/).some(w => w.startsWith(words)) ||
    item.label.toLowerCase().replace(/[\s.]/g, '').startsWith(words))
}
