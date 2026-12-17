import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import App from '../../src/App.vue'
import Users from '../../src/modules/identity/Users.vue'
import { currentUser } from '../../src/modules/identity/session'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/identity/session', () => ({ currentUser:vi.fn() }))
vi.mock('../../src/modules/wiki/api', () => ({ api:vi.fn(), message:String }))
const admin = {username:'owner',name:'Owner',role:'ADMIN',mustChange:false} as const

it.each(['ADMIN','KLA',null] as const)('limits sidebar and tool routes for %s',async role => {
  history.replaceState(null,'','#database-exporter')
  vi.mocked(currentUser).mockResolvedValue(role ? {...admin,role} : null)
  vi.mocked(api).mockClear().mockResolvedValue([])
  const view = mount(App)
  await flushPromises()
  const canExport = role === 'ADMIN' || role === 'KLA'
  expect(view.find('a[href="#calendar"]').exists()).toBe(true)
  expect(view.find('a[href="#users"]').exists()).toBe(role==='ADMIN')
  expect(view.find('a[href="#database-exporter"]').exists()).toBe(canExport)
  expect(view.find('.export-page').exists()).toBe(canExport)
  expect(view.text().includes('Connections')).toBe(role==='ADMIN')
  expect(vi.mocked(api).mock.calls.some(([path])=>path==='public/export/sources')).toBe(canExport)
  view.unmount()
  history.replaceState(null,'','/')
})

it('requires a new password before rendering the workspace',async () => {
  vi.mocked(currentUser).mockResolvedValue({...admin,mustChange:true})
  vi.mocked(api).mockClear().mockResolvedValue(undefined)
  const view = mount(App)
  await flushPromises()
  expect(view.find('#sidebar').exists()).toBe(false)
  const inputs = view.findAll('input')
  for (const field of inputs) await field.setValue('owner')
  expect(view.get('.primary').attributes('disabled')).toBeDefined()
  for (const field of inputs) await field.setValue('synthetic-password')
  await view.get('form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('account/password','POST',{password:'synthetic-password'})
  expect(view.text()).toContain('Sign in to DMS')
  view.unmount()
})

it('creates an account without posting or displaying a password hash',async () => {
  vi.mocked(api).mockClear().mockResolvedValue([])
  const view = mount(Users,{props:{username:'owner'}})
  await flushPromises()
  await view.get('button.primary').trigger('click')
  const fields = view.findAll('dialog input')
  await fields[0].setValue('Test reader')
  await fields[1].setValue('reader')
  const toggle = view.get('[role=switch]')
  expect(toggle.attributes('aria-checked')).toBe('true')
  await toggle.trigger('click')
  expect(toggle.attributes('aria-checked')).toBe('false')
  expect(view.get('[role=combobox]').text()).toBe('KLA')
  await view.get('[role=combobox]').trigger('click')
  expect(view.findAll('[role=option]').map(option => option.text())).toEqual(['Admin','KLA'])
  await view.findAll('[role=option]')[1].trigger('click')
  await view.get('form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('users','POST',{name:'Test reader',username:'reader',role:'KLA',enabled:false,reset:false,version:0})
  view.unmount()
})
