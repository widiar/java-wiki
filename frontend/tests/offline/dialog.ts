import { createApp, h, ref } from 'vue'
import DiagramDialog from '../../src/modules/diagram/DiagramDialog.vue'

const open = ref(true)
const result = ref({ xml: '', size: 0, type: '' })
createApp({
  render() {
    return open.value ? h(DiagramDialog, {
      xml: result.value.xml,
      onCancel() { open.value = false },
      onSave(xml: string, file: File) {
        result.value = { xml, size: file.size, type: file.type }
        open.value = false
      },
    }) : [
      h('output', JSON.stringify(result.value)),
      h('button', { onClick: () => { open.value = true } }, 'Buka ulang'),
    ]
  },
}).mount('#root')
