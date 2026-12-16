import { Node } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import GraphView from './GraphView.vue'

import type { SavedGraph } from './graphModel'
export interface GraphActions {
  edit(graph: SavedGraph): void
  updated(id: number): SavedGraph | undefined
  enabled(): boolean
}

export const GraphBlock = Node.create({
  name: 'graph', group: 'block', atom: true, selectable: true,
  addOptions: () => ({ publicOnly: false, actions: undefined as GraphActions | undefined }),
  addAttributes: () => ({ id: { default: null } }),
  renderHTML: ({ node }) => ['figure', { 'data-graph-id': node.attrs.id }, 'Cinematic Flow'],
  addNodeView: () => VueNodeViewRenderer(GraphView),
})
