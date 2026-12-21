import Page from '../../src/modules/wiki/Page.vue'
import { flushPromises, mount } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import { Editor } from '@tiptap/vue-3'
import { documentExtensions } from '../../src/modules/editor/document'
import { draftFiles } from '../../src/modules/editor/images'
import Ips from '../../src/modules/editor/InfrastructureIps.vue'
import { ipList } from '../../src/modules/editor/ipList'
import { server } from '../../src/modules/editor/infrastructure'
import Field from '../../src/modules/editor/InfrastructureField.vue'
import Dialog from '../../src/modules/editor/InfrastructureDialog.vue'

const initial = {
  showSsh: true, icon: 'Server' as const, title: 'Batch',
  servers: ['DEV', 'UAT'].map((env,i) => ({ ...server(String(i+1)), env, host: env.toLowerCase() })),
  accounts: [{ label: 'Support', ids: ['1','2'], usernameShared: true, passwordShared: false,
    username: { all: 'demo-user' }, password: { '1': 'sample-dev', '2': 'sample-uat' } }],
}

it('starts collapsed and toggles server details from the block title', async () => {
  const content = JSON.stringify({ type: 'doc', content: [{ type: 'infrastructure', attrs: initial }] })
  const view = mount(Page, { props: { page: { id: 1, author: '', modified: '', title: 'Test', content } } })
  await flushPromises()
  const title = view.get('.infra .section-toggle')
  expect(title.attributes('aria-expanded')).toBe('false')
  expect(view.find('.servers').exists()).toBe(false)
  await title.trigger('click')
  expect(view.get('.servers').text()).toContain('DEV')
  await title.trigger('click')
  expect(view.find('.servers').exists()).toBe(false)
  view.unmount()
})

it('preserves credentials in the editor document but omits them from clipboard HTML', () => {
  const editor = new Editor({ extensions: documentExtensions(draftFiles()), content: {
    type: 'doc', content: [{ type: 'infrastructure', attrs: initial }],
  } })
  expect(editor.getJSON().content?.[0].attrs).toEqual(initial)
  expect(editor.getHTML()).not.toMatch(/demo-user|sample-dev|sample-uat/)
  editor.destroy()
})

it('keeps CIDR and shorthand IP entries intact when editing', async () => {
  const view = mount(Dialog, { props: { initial } })
  const inputs = view.findAll('input[placeholder*="192.0.2.0/24"]')
  await inputs[0].setValue('192.0.2.0/24')
  await inputs[1].setValue('10.8.43.202/203')
  await view.get('form').trigger('submit')
  expect(view.emitted('save')?.[0][0]).toMatchObject({
    servers: [{ ip: '192.0.2.0/24' }, { ip: '10.8.43.202/203' }],
  })
  view.unmount()
})

it('saves the SSH switch for the block and active status per server', async () => {
  const view = mount(Dialog, { props: { initial } })
  const [ssh, dev, uat] = view.findAll('[role=switch]')
  expect(ssh.attributes('aria-checked')).toBe('true')
  expect(dev.attributes('aria-checked')).toBe('false')
  await ssh.trigger('click')
  await dev.trigger('click')
  expect(uat.attributes('aria-checked')).toBe('false')
  await view.get('form').trigger('submit')
  expect(view.emitted('save')?.[0][0]).toMatchObject({ showSsh: false, servers: [{ active: true }, { active: false }] })
  view.unmount()
})

it('only submits values for assigned servers and selected sharing modes', async () => {
  const view = mount(Dialog, { props: { initial } })
  await view.get('.infra-icons button:last-child').trigger('click')
  await view.get('input[placeholder="batch.example.com"]').setValue('batch.example.org')
  await view.findAll('.infra-tabs button')[1].trigger('click')
  expect(view.findAll('.secret-input input')).toHaveLength(3)
  await view.findAll('input[type=checkbox]')[1].setValue(false)
  await view.get('form').trigger('submit')
  expect(view.emitted('save')?.[0][0]).toMatchObject({ icon: 'Messaging', servers: [{ dns: 'batch.example.org' }, {}], accounts: [{ ids: ['1'], username: { all: 'demo-user' } }] })
  expect(JSON.stringify(view.emitted('save'))).not.toContain('sample-uat')
  view.unmount()
})

it('copies without revealing, hides after 15 seconds and removes restricted controls', async () => {
  const writeText = vi.fn().mockResolvedValue(undefined)
  vi.stubGlobal('navigator', { clipboard: { writeText } })
  vi.useFakeTimers()
  const view = mount(Field, { props: { label: 'Password', secret: true, value: 'demo-secret' } })
  try {
    await view.get('[aria-label="Copy Password"]').trigger('click')
    expect(writeText).toHaveBeenCalledWith('demo-secret')
    expect(view.html()).not.toContain('demo-secret')
    await view.get('[aria-label="Reveal Password"] .masked').trigger('click')
    await view.get('[aria-label="Hide Password"] code').trigger('click')
    expect(view.html()).not.toContain('demo-secret')
    await view.get('.masked').trigger('click')
    expect(view.text()).toContain('demo-secret')
    await vi.advanceTimersByTimeAsync(15000)
    expect(view.html()).not.toContain('demo-secret')
    await view.setProps({ restricted: true })
    expect(view.find('[data-blur]').exists()).toBe(true)
    expect(view.find('[aria-label="Copy Password"]').exists()).toBe(false)
  } finally {
    view.unmount()
    vi.useRealTimers()
    vi.unstubAllGlobals()
  }
})

it('adds and removes custom fields and discards passwords for the entire account', async () => {
  const view = mount(Dialog, { props: { initial } })
  const add = view.findAll('button').find(b => b.text() === 'Add field')!
  await add.trigger('click')
  expect(view.get('[type=submit]').attributes('disabled')).toBeDefined()
  await view.get('[placeholder="Service"]').setValue('Zone')
  await view.get('[placeholder="Service name"]').setValue('east')
  await add.trigger('click')
  await view.findAll('[aria-label="Remove field"]')[1].trigger('click')
  await view.findAll('.infra-tabs button')[1].trigger('click')
  await view.findAll('label').find(l => l.text() === 'No password')!.get('input').setValue(true)
  expect(view.findAll('.secret-input input')).toHaveLength(1)
  await view.get('form').trigger('submit')
  const data = view.emitted('save')?.[0][0]
  expect(data).toMatchObject({
    servers: [{ customFields: [{ label: 'Zone', value: 'east' }] }, {}],
    accounts: [{ noPassword: true, passwordShared: false, username: { all: 'demo-user' } }],
  })
  expect(JSON.stringify(data)).not.toContain('sample-')
  view.unmount()
})

it('copies individual IPs and custom values and omits actions for absent passwords', async () => {
  const attrs = structuredClone(initial)
  Object.assign(attrs.servers[0], { ip: '10.8.43.202/203', port: '22', customFields: [{ label: 'Zone', value: 'east' }] })
  Object.assign(attrs.accounts[0], { noPassword: true, password: {} })
  const content = JSON.stringify({ type: 'doc', content: [{ type: 'infrastructure', attrs }] })
  const view = mount(Page, { props: { page: { id: 1, author: '', modified: '', title: 'Test', content } } })
  await flushPromises()
  const writeText = vi.fn().mockResolvedValue(undefined)
  vi.stubGlobal('navigator', { clipboard: { writeText } })
  try {
    await view.get('.section-toggle').trigger('click')
    for (const button of view.findAll('[aria-label="Copy IP"]')) await button.trigger('click')
    await view.get('[aria-label="Copy Zone"]').trigger('click')
    expect(writeText.mock.calls).toEqual([['10.8.43.202'], ['10.8.43.203'], ['east']])
    expect(view.text()).toContain('Password: None')
    expect(view.find('[aria-label="Copy Password"], .open-ssh').exists()).toBe(false)
  } finally {
    vi.unstubAllGlobals()
    view.unmount()
  }
})

it.each([
  ['10.8.43.202/24', 254, '10.8.43.1', '10.8.43.254'],
  ['10.8.43.202/30', 2, '10.8.43.201', '10.8.43.202'],
  ['10.8.43.202/31', 2, '10.8.43.202', '10.8.43.203'],
  ['10.8.43.202/32', 1, '10.8.43.202', '10.8.43.202'],
  ['0.0.0.0/0', 4294967294, '0.0.0.1', '255.255.255.254'],
  ['legacy/entry', 1, 'legacy/entry', 'legacy/entry'],
] as const)('lists usable addresses for %s', (ip, count, first, last) => {
  const list = ipList(ip)
  expect(list.count).toBe(count)
  expect(list.at(0)).toBe(first)
  expect(list.at(count - 1)).toBe(last)
})

it('pages through a subnet and resets the list after editing', async () => {
  const view = mount(Ips, { props: { ip: '10.0.0.0/28' } })
  expect(view.findAll('code')).toHaveLength(8)
  await view.get('[aria-label="Next IPs"]').trigger('click')
  expect(view.findAll('code')).toHaveLength(6)
  expect(view.get('code').text()).toBe('10.0.0.9')
  await view.setProps({ ip: '10.0.0.7' })
  expect(view.get('code').text()).toBe('10.0.0.7')
  view.unmount()
})
