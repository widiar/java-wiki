import { test, expect } from '@playwright/test'
import { login } from './login'

test('ruang baru bertahan setelah muat ulang', async ({ page }) => {
  await login(page)
  const name = 'Ruang ' + crypto.randomUUID()
  await page.getByRole('button', { name: /New space/ }).click()
  await expect(page.getByRole('button', { name: 'Create space' })).toBeDisabled()
  await page.getByLabel('Space name').fill(name)
  await page.getByRole('button', { name: 'Create space' }).click()
  await expect(page.getByText(name)).toBeVisible()
  await page.reload()
  await expect(page.getByText(name)).toBeVisible()
})
