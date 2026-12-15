import { mount } from '@vue/test-utils'
import { expect, it } from 'vitest'
import Shell from '../../src/modules/platform/Shell.vue'

it('mempertahankan tema, menampilkan isi dan mengontrol panel navigasi', async () => {
  localStorage.clear()
  const open = () => mount(Shell, { props: { username: 'Ana' }, slots: { default: 'Isi dokumen' } })
  const shell = open()
  expect(shell.get('main').text()).toContain('Isi dokumen')
  await shell.get('button[aria-label="Gunakan tema gelap"]').trigger('click')
  expect(shell.attributes('data-theme')).toBe('dark')
  shell.unmount()
  const next = open()
  expect(next.attributes('data-theme')).toBe('dark')
  const toggle = next.get('[aria-controls="sidebar"]')
  await toggle.trigger('click')
  expect(toggle.attributes('aria-expanded')).toBe('false')
  await next.get('button[aria-label="Gunakan tema terang"]').trigger('click')
  expect(next.attributes('data-theme')).toBe('light')
  next.unmount()
})
