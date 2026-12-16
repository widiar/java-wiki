import { mount, flushPromises } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import Login from '../../src/modules/identity/Login.vue'

afterEach(() => { vi.unstubAllGlobals() })

it('menampilkan pesan umum dan menghapus kata sandi saat login ditolak', async () => {
  const fetch = vi.fn()
    .mockResolvedValueOnce(Response.json({ header: 'X-CSRF-TOKEN', token: 'sample' }))
    .mockResolvedValueOnce(new Response(null, { status: 401 }))
  vi.stubGlobal('fetch', fetch)
  const form = mount(Login)
  await form.get('input[name=username]').setValue('contoh')
  await form.get('input[name=password]').setValue('test-only')
  await form.get('form').trigger('submit')
  await flushPromises()
  expect(fetch).toHaveBeenLastCalledWith('/api/login', expect.objectContaining({
    method: 'POST', headers: { 'X-CSRF-TOKEN': 'sample' },
  }))
  expect(form.get('[role=alert]').text()).toBe('Invalid username or password.')
  expect(form.get<HTMLInputElement>('input[name=password]').element.value).toBe('')
  expect(form.emitted('authenticated')).toBeUndefined()
})

it('follows the saved dark theme and returns to public pages from the card', async () => {
  localStorage.setItem('dms-theme', 'dark')
  const form = mount(Login)
  expect(form.get('main').attributes('data-theme')).toBe('dark')
  await form.get('.back').trigger('click')
  expect(form.emitted('back')).toHaveLength(1)
  localStorage.removeItem('dms-theme')
})
