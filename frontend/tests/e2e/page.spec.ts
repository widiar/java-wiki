import { test, expect } from '@playwright/test'
import { login } from './login'

test('halaman terbuka kembali dari URL', async ({ page }) => {
  await login(page)
  const title = 'Catatan ' + crypto.randomUUID()
  await page.getByRole('button', { name: /New space/ }).click()
  await page.getByLabel('Space name').fill(title + ' tim')
  await page.getByRole('button', { name: 'Create space' }).click()
  await page.locator('section').filter({ hasText: title + ' tim' }).last().getByRole('button', { name: /New page in/ }).click()
  await page.getByLabel('Page title').fill(title)
  await page.getByRole('button', { name: 'Create page' }).click()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
  await page.reload()
  await expect(page.getByRole('heading', { name: title })).toBeVisible()
})
