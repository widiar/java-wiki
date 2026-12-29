import { VueNodeViewRenderer } from '@tiptap/vue-3'
import DiagramView from '../diagram/DiagramView.vue'
import { uuid } from '../../shared/uuid'
import { Node, type JSONContent } from '@tiptap/core'

/**
 * Tracks images picked in the editor but not saved yet.
 *
 * A new file gets a `draft-<uuid>` id that is used as the node's id until save; it is shown
 * through a blob URL. `prepare` builds the multipart save request: the page JSON plus every
 * draft file still referenced by an image or diagram node (including diagram page previews).
 * The server stores them and swaps the draft ids for real image ids.
 */
export function draftFiles() {
  const files = new Map<string, File>()
  const urls = new Map<string, string>()
  function url(id: string) {
    const file = files.get(id)
    if (!file) return '/api/images/' + id
    if (!urls.has(id)) urls.set(id, URL.createObjectURL(file))
    return urls.get(id)!
  }
  return {
    add(file: File, diagram = false) {
      if (diagram && file.type === 'image/svg+xml' && file.size <= 5242880) {
        const key = 'draft-svg-' + uuid()
        files.set(key, file)
        return key
      }
      if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 5242880) {
        throw new Error('Choose PNG, JPEG or WebP up to 5 MiB.')
      }
      const key = 'draft-' + uuid()
      files.set(key, file)
      return key
    },
    url,
    clear() {
      urls.forEach(value => URL.revokeObjectURL(value))
      urls.clear()
      files.clear()
    },
    prepare(page: { content: JSONContent; title?: string; modified?: string; visibility?: string }) {
      const data = new FormData()
      data.set('page', new Blob([JSON.stringify(page, (key, value) => value === null && ['pages', 'cellFill', 'cellInk'].includes(key) ? undefined : value)], { type: 'application/json' }))
      function visit(node: JSONContent) {
        const id = node.attrs?.id
        const file = files.get(id)
        if (file && ['image', 'diagram', 'excalidraw'].includes(node.type ?? '')) data.set(id, file)
        if (node.type === 'diagram') {
          for (const page of node.attrs?.pages ?? []) {
            const preview = files.get(page.id)
            if (preview) data.set(page.id, preview)
          }
        }
        node.content?.forEach(visit)
      }
      visit(page.content)
      return data
    },
    diagram: Node.create({
      name: 'diagram', group: 'block', atom: true, draggable: true,
      addOptions: () => ({ previewUrl: url, label: 'Draw.io diagram', editing: undefined as (() => boolean) | undefined }),
      addNodeView: () => VueNodeViewRenderer(DiagramView),
      addAttributes: () => ({ id: { default: null }, xml: { default: '' }, pages: { default: null } }),
      renderHTML: ({ node }) => ['figure', { class: 'diagram' },
        ['img', { src: url(node.attrs.id), alt: 'Draw.io diagram' }],
        ['figcaption', {}, 'Draw.io diagram']],
    }),
    excalidraw: Node.create({
      name: 'excalidraw', group: 'block', atom: true, draggable: true,
      addOptions: () => ({ previewUrl: url, label: 'Excalidraw drawing', editing: undefined as (() => boolean) | undefined }),
      addNodeView: () => VueNodeViewRenderer(DiagramView),
      addAttributes: () => ({ id: { default: null }, scene: { default: '' } }),
      renderHTML: ({ node }) => ['figure', { class: 'diagram' },
        ['img', { src: url(node.attrs.id), alt: 'Excalidraw drawing' }],
        ['figcaption', {}, 'Excalidraw drawing']],
    }),
    extension: Node.create({
      name: 'image', group: 'block', atom: true, draggable: true,
      addAttributes: () => ({ id: { default: null } }),
      renderHTML: ({ node }) => ['img', { src: url(node.attrs.id), alt: 'Documentation image' }],
    }),
  }
}
