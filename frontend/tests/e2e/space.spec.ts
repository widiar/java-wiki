import { test, expect } from '@playwright/test'
import { login } from './login'

test('ruang baru bertahan setelah muat ulang', async ({ page }) => {
  await login(page)
  const name = 'Ruang ' + crypto.randomUUID()
  await page.getByRole('button', { name: /Ruang baru/ }).click()
  await expect(page.getByRole('button', { name: 'Buat ruang' })).toBeDisabled()
  await page.getByLabel('Nama ruang').fill(name)
  await page.getByRole('button', { name: 'Buat ruang' }).click()
  await expect(page.getByText(name)).toBeVisible()
  await page.reload()
  await expect(page.getByText(name)).toBeVisible()
})
