import { login } from './login'
import { test, expect } from '@playwright/test'

test('akun internal bisa masuk dan keluar', async ({ page }) => {
  await login(page)
  await page.getByRole('button', { name: 'User profile' }).click()
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible()
  await page.reload()
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible()
})

test('failed sign-in returns to public reading without granting write access', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByLabel('Username').fill('synthetic-' + crypto.randomUUID())
  await page.getByLabel('Password').fill('invalid-test-only')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toHaveText('Invalid username or password.')
  await page.getByRole('button', { name: 'Back to public pages' }).click()
  await expect(page.getByRole('button', { name: 'Sign in' })).toBeVisible()
})
