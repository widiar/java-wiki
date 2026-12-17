import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import { currentUser } from '../../src/modules/identity/session'
import App from '../../src/App.vue'

vi.mock('../../src/modules/identity/session', () => ({ currentUser: vi.fn() }))
it('removes member state on expiry and ignores a late refresh', async () => {
  const account = {username:'Member',name:'Member',role:'ADMIN',mustChange:false} as const
  let late!: (name: typeof account) => void
  vi.mocked(currentUser).mockResolvedValueOnce(account).mockImplementationOnce(() => new Promise(resolve => { late = resolve }))
  const view = mount(App, { global: { stubs: {
    Wiki: { template: '<button @click="$emit(\'dirty\',true)">Private draft</button>' },
    GuestReader: { template: '<div>Guest</div>' },
  } } })
  await flushPromises()
  await view.get('button').trigger('click')
  window.dispatchEvent(new Event('pageshow'))
  window.dispatchEvent(new Event('session-expired'))
  late?.(account)
  await flushPromises()
  expect(view.text()).toBe('Guest')
  view.unmount()
})
