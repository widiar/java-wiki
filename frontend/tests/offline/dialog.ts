import type { ExportedPage } from '../../src/modules/diagram/pages'
import { createApp, h, ref } from 'vue'
import DiagramDialog from '../../src/modules/diagram/DiagramDialog.vue'

function sheet(id: string, width: number) {
  return `<diagram id="${id}" name="${id}"><mxGraphModel><root><mxCell id="0"/><mxCell id="1" parent="0"/>
    <mxCell id="2" value="${id}" vertex="1" parent="1"><mxGeometry width="${width}" height="60" as="geometry"/></mxCell>
    </root></mxGraphModel></diagram>`
}
const open = ref(true)
const result = ref({ xml: '', size: 0, type: '', pages: [] as { name: string; bytes: number }[] })
createApp({
  render() {
    return open.value ? h(DiagramDialog, {
      xml: result.value.xml,
      onCancel() { open.value = false },
      onSave(xml: string, pages: ExportedPage[]) {
        const file = pages[0].file
        result.value = { xml, size: file.size, type: file.type, pages: pages.map(p => ({ name: p.name, bytes: p.file.size })) }
        open.value = false
      },
    }) : [
      h('button', { onClick: () => {
        result.value.xml = '<mxfile>' + sheet('Overview', 120) + sheet('Details', 350) + '</mxfile>'
        open.value = true
      } }, 'Multiple pages'),
      h('output', JSON.stringify(result.value)),
      h('button', { onClick: () => { open.value = true } }, 'Reopen'),
    ]
  },
}).mount('#root')
