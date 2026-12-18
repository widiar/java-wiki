import Page from '../../src/modules/wiki/Page.vue'
import { flushPromises, mount } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import { Editor } from '@tiptap/vue-3'
import { documentExtensions } from '../../src/modules/editor/document'
import { draftFiles } from '../../src/modules/editor/images'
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
