import { uuid } from '../../shared/uuid'
import { Node, type JSONContent } from '@tiptap/core'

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
    add(file: File) {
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
      data.set('page', new Blob([JSON.stringify(page)], { type: 'application/json' }))
      function visit(node: JSONContent) {
        const id = node.attrs?.id
        const file = files.get(id)
        if (file && (node.type === 'image' || node.type === 'diagram')) data.set(id, file)
        node.content?.forEach(visit)
      }
      visit(page.content)
      return data
    },
    diagram: Node.create({
      name: 'diagram', group: 'block', atom: true, draggable: true,
      addAttributes: () => ({ id: { default: null }, xml: { default: '' } }),
      renderHTML: ({ node }) => ['figure', { class: 'diagram' },
        ['img', { src: url(node.attrs.id), alt: 'Draw.io diagram' }],
        ['figcaption', {}, 'Draw.io diagram']],
    }),
    extension: Node.create({
      name: 'image', group: 'block', atom: true, draggable: true,
      addAttributes: () => ({ id: { default: null } }),
      renderHTML: ({ node }) => ['img', { src: url(node.attrs.id), alt: 'Documentation image' }],
    }),
  }
}
