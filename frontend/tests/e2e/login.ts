import type { Page } from '@playwright/test'

export async function login(page: Page, second = false) {
  const username = second ? process.env.DMS_SECOND_USER : process.env.DMS_TEST_USER
  const password = second ? process.env.DMS_SECOND_PASSWORD : process.env.DMS_TEST_PASSWORD
  if (!username || !password) throw new Error('Siapkan DMS_TEST_USER dan DMS_TEST_PASSWORD untuk akun uji.')
  await page.goto('/')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByLabel('Username').fill(username)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  if (process.env.DMS_THEME === 'dark') await page.getByRole('button', { name: 'Use dark theme' }).click()
}
