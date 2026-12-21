import type { ExportedPage } from '../../src/modules/diagram/pages'
import { Editor, EditorContent } from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import { draftFiles } from '../../src/modules/editor/images'
import { createApp, h, ref, shallowRef } from 'vue'
import DiagramDialog from '../../src/modules/diagram/DiagramDialog.vue'

function sheet(id: string, width: number) {
  return `<diagram id="${id}" name="${id}"><mxGraphModel><root><mxCell id="0"/><mxCell id="1" parent="0"/>
    <mxCell id="2" value="${id}" vertex="1" parent="1"><mxGeometry width="${width}" height="60" as="geometry"/></mxCell>
    </root></mxGraphModel></diagram>`
}
// Simulate an invalid vector on just the second sheet, keeping real PNG export.
let failDetails = false
window.addEventListener('message', event => {
  if (!failDetails || event.origin !== location.origin || typeof event.data !== 'string') return
  const msg = JSON.parse(event.data)
  if (msg.event === 'export' && msg.format === 'svg' && msg.data?.includes('Details')) {
    failDetails = false
    event.stopImmediatePropagation()
    window.dispatchEvent(new MessageEvent('message', {
      source: event.source, origin: event.origin, data: JSON.stringify({ ...msg, data: 'invalid' }),
    }))
  }
}, true)
const open = ref(true)
const editor = shallowRef<Editor>()
const images = draftFiles()
function preview(pages: ExportedPage[]) {
  editor.value?.destroy()
  images.clear()
  const previews = pages.map(p => ({ name: p.name, id: images.add(p.file, true) }))
  editor.value = new Editor({
    extensions: [StarterKit, images.diagram], editable: false,
    content: { type: 'doc', content: [{ type: 'diagram', attrs: { id: previews[0].id, pages: previews } }] },
  })
}
const result = ref({ xml: '', size: 0, type: '', pages: [] as { name: string; bytes: number }[] })
createApp({
  render() {
    return open.value ? h(DiagramDialog, {
      xml: result.value.xml,
      onCancel() { open.value = false },
      async onSave(xml: string, pages: ExportedPage[]) {
        preview(pages)
        const file = pages[0].file
        result.value = { xml, size: file.size, type: file.type, pages: await Promise.all(pages.map(async p => ({ name: p.name, bytes: p.file.size, type: p.file.type, svg: p.file.type === 'image/svg+xml' ? await p.file.text() : undefined }))) }
        open.value = false
      },
    }) : [
      h('button', { onClick: () => {
        result.value.xml = '<mxfile>' + sheet('Overview', 120) + sheet('Details', 350) + '</mxfile>'
        open.value = true
      } }, 'Multiple pages'),
      h('button', { onClick: () => { failDetails = true; open.value = true } }, 'Test fallback'),
      h('pre', JSON.stringify(result.value)),
      h(EditorContent, { editor: editor.value }),
      h('button', { onClick: () => { open.value = true } }, 'Reopen'),
    ]
  },
}).mount('#root')
