import { nextTick } from "vue"
import { mount } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import DiagramDialog from '../../src/modules/diagram/DiagramDialog.vue'

it('membatasi ekspor ke editor aktif dan mengabaikan pesan lintas origin', async () => {
  HTMLDialogElement.prototype.showModal = vi.fn()
  const view = mount(DiagramDialog, { props: { xml: '<mxfile/>' }, attachTo: document.body })
  expect(view.get('iframe').attributes('src')).toContain('lang=en')
  const source = view.get<HTMLIFrameElement>('iframe').element.contentWindow!
  const send = vi.spyOn(source, 'postMessage').mockImplementation(() => {})
  function init(origin: string, from: Window) {
    window.dispatchEvent(new MessageEvent('message', { origin, source: from, data: '{"event":"init"}' }))
  }
  init('https://external.invalid', source)
  init(location.origin, window)
  expect(send).not.toHaveBeenCalled()
  init(location.origin, source)
  expect(send).toHaveBeenCalledWith(JSON.stringify({ action: 'load', xml: '<mxfile/>' }), location.origin)
  await nextTick()
  await view.get('[data-apply]').trigger('click')
  expect(send).toHaveBeenLastCalledWith(JSON.stringify({ action: 'export', format: 'png' }), location.origin)
  expect(view.emitted('save')).toBeUndefined()
  view.unmount()
})
