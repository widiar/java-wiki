import { test, expect } from '@playwright/test'
import { login } from './login'

test('tema gelap bertahan dan panel dapat dikendalikan lewat keyboard', async ({ page }) => {
  await login(page)
  await page.getByRole('button', { name: 'Use dark theme' }).press('Enter')
  await page.reload()
  await expect(page.getByRole('button', { name: 'Use light theme' })).toBeVisible()
  await page.getByRole('button', { name: 'Navigation panel' }).press('Space')
  await expect(page.getByRole('navigation', { name: 'Main navigation' })).toBeHidden()
})
