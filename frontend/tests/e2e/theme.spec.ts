import { test, expect } from '@playwright/test'
import { login } from './login'

test('tema gelap bertahan dan panel dapat dikendalikan lewat keyboard', async ({ page }) => {
  await login(page)
  await page.getByRole('button', { name: 'Gunakan tema gelap' }).press('Enter')
  await page.reload()
  await expect(page.getByRole('button', { name: 'Gunakan tema terang' })).toBeVisible()
  await page.getByRole('button', { name: 'Panel navigasi' }).press('Space')
  await expect(page.getByRole('navigation', { name: 'Navigasi utama' })).toBeHidden()
})
