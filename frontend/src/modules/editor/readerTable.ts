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
    return ({ node, view, HTMLAttributes }) => {
      if (!view.editable && node.attrs.interactive && hasHeader(node) && !TableMap.get(node).map.includes(0)) {
        const dom = document.createElement('div')
        dom.className = 'reader-table'
        dom.contentEditable = 'false'
        const app = createApp(TableReader, { table: node, parentView: view })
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
