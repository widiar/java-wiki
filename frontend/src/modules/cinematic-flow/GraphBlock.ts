import { Node } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import GraphView from './GraphView.vue'

export const GraphBlock = Node.create({
  name: 'graph', group: 'block', atom: true, selectable: true,
  addOptions: () => ({ publicOnly: false }),
  addAttributes: () => ({ id: { default: null } }),
  renderHTML: ({ node }) => ['figure', { 'data-graph-id': node.attrs.id }, 'Cinematic Flow'],
  addNodeView: () => VueNodeViewRenderer(GraphView),
})
