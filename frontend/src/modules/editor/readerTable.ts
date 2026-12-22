import { TableMap } from '@tiptap/pm/tables'
import { Table, TableView } from '@tiptap/extension-table'
import { createApp } from 'vue'
import { hasHeader } from './tableData'
import TableReader from './TableReader.vue'

export const ReaderTable = Table.extend({
  addAttributes() {
    return {
      interactive: { default: false, rendered: false },
      stickyHeader: { default: false, rendered: false },
    }
  },
  addNodeView() {
    return ({ node, view, getPos, HTMLAttributes }) => {
      if (!view.editable && node.attrs.interactive && hasHeader(node) && !TableMap.get(node).map.includes(0)) {
        const dom = document.createElement('div')
        dom.className = 'reader-table'
        dom.contentEditable = 'false'
        let index = 0
        view.state.doc.nodesBetween(0, getPos() ?? 0, other => {
          if (other.type === node.type) index++
        })
        const app = createApp(TableReader, { table: node, parentView: view, index })
        app.mount(dom)
        return {
          dom, stopEvent: () => true, ignoreMutation: () => true,
          destroy: () => app.unmount(),
        }
      }
      const normal = new TableView(node, this.options.cellMinWidth, view, HTMLAttributes)
      if (node.attrs.stickyHeader && hasHeader(node)) normal.dom.classList.add('sticky-table')
      return normal
    }
  },
})
