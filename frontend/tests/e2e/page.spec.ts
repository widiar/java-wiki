import { test, expect } from '@playwright/test'
import { login } from './login'

test('halaman terbuka kembali dari URL', async ({ page }) => {
  await login(page)
  const title = 'Catatan ' + crypto.randomUUID()
  await page.getByRole('button', { name: /Ruang baru/ }).click()
  await page.getByLabel('Nama ruang').fill(title + ' tim')
  await page.getByRole('button', { name: 'Buat ruang' }).click()
  await page.locator('section').filter({ hasText: title + ' tim' }).last().getByText('Halaman baru', { exact: false }).click()
  await page.getByLabel('Judul halaman').fill(title)
  await page.getByRole('button', { name: 'Buat halaman' }).click()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
  await page.reload()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
})
