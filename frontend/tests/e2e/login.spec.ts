import { login } from './login'
import { test, expect } from '@playwright/test'

test('akun internal bisa masuk dan keluar', async ({ page }) => {
  await login(page)
  await page.getByRole('button', { name: 'Keluar' }).click()
  await expect(page.getByRole('heading', { name: 'Masuk ke DMS' })).toBeVisible()
  await page.reload()
  await expect(page.getByLabel('Nama pengguna')).toBeVisible()
})
