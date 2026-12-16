import { login } from './login'
import { test, expect } from '@playwright/test'

test('akun internal bisa masuk dan keluar', async ({ page }) => {
  await login(page)
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page.getByRole('heading', { name: 'Sign in to DMS' })).toBeVisible()
  await page.reload()
  await expect(page.getByLabel('Username')).toBeVisible()
})
