import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import Select from '../../src/shared/Select.vue'

const options = [{ value: 'a', label: 'Alpha' }, { value: 'b', label: 'Beta' }, { value: 'c', label: 'Gamma' }]

it('opens a themed listbox and picks with the mouse', async () => {
  const view = mount(Select, { props: { options, modelValue: 'a', label: 'Letter' }, attachTo: document.body })
  const trigger = view.get('button[role=combobox]')
  expect(trigger.text()).toBe('Alpha')
  await trigger.trigger('click')
  expect(view.findAll('[role=option]')).toHaveLength(3)
  await view.findAll('[role=option]')[2]!.trigger('click')
  expect(view.emitted('update:modelValue')).toEqual([['c']])
  expect(view.find('[role=listbox]').exists()).toBe(false)
  view.unmount()
})

it('moves with arrows, selects with Enter and closes with Escape without changing the value', async () => {
  const view = mount(Select, { props: { options, modelValue: 'a' }, attachTo: document.body })
  const root = view.get('.dms-select')
  await root.trigger('keydown', { key: 'ArrowDown' })
  await root.trigger('keydown', { key: 'ArrowDown' })
  expect(view.get('button').attributes('aria-activedescendant')).toMatch(/-1$/)
  await root.trigger('keydown', { key: 'Enter' })
  expect(view.emitted('update:modelValue')).toEqual([['b']])
  await root.trigger('keydown', { key: 'Enter' })
  await root.trigger('keydown', { key: 'Escape' })
  expect(view.find('[role=listbox]').exists()).toBe(false)
  expect(view.emitted('update:modelValue')).toHaveLength(1)
  view.unmount()
})
