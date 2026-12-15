import { test, expect } from '@playwright/test'

test('akun internal bisa masuk dan keluar', async ({ page }) => {
  const username = process.env.DMS_TEST_USER
  const password = process.env.DMS_TEST_PASSWORD
  if (!username || !password) throw new Error('Siapkan DMS_TEST_USER dan DMS_TEST_PASSWORD untuk akun uji.')
  await page.goto('/')
  await page.getByLabel('Nama pengguna').fill(username)
  await page.getByLabel('Kata sandi').fill(password)
  await page.getByRole('button', { name: 'Masuk' }).click()
  await page.getByRole('button', { name: 'Keluar' }).click()
  await expect(page.getByRole('heading', { name: 'Masuk ke DMS' })).toBeVisible()
  await page.reload()
  await expect(page.getByLabel('Nama pengguna')).toBeVisible()
})
