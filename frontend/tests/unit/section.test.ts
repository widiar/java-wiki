import { mount, flushPromises } from '@vue/test-utils'
import { expect, it } from 'vitest'
import Page from '../../src/modules/wiki/Page.vue'

it('starts collapsed, reveals text for admins and opens the section for editing', async () => {
  const content = JSON.stringify({ type: 'doc', content: [
    { type: 'collapsible', attrs: { title: 'Notes' }, content: [
      { type: 'paragraph', content: [{ type: 'text', text: 'Secret', marks: [{ type: 'blur' }] }] },
    ] },
  ] })
  const view = mount(Page, { props: { page: { id: 1, author: '', modified: '', title: 'Test', content } } })
  await flushPromises()
  const toggle = view.get('.section-block button')
  expect(toggle.attributes('aria-expanded')).toBe('false')
  await toggle.trigger('click')
  expect(toggle.attributes('aria-expanded')).toBe('true')
  await view.get('[data-blur]').trigger('click')
  expect(view.get('[data-visible]').text()).toBe('Secret')
  await view.get('[data-blur]').trigger('keydown', { key: 'Enter' })
  expect(view.find('[data-visible]').exists()).toBe(false)
  await toggle.trigger('click')
  await view.get('[data-edit]').trigger('click')
  expect(view.get('.section-body').attributes('style') ?? '').not.toContain('display: none')
  await view.get('[aria-label="Section title"]').setValue('Updated')
  expect(view.text()).toContain('Unsaved changes')
  view.unmount()
})
