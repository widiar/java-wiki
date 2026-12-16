import { test, expect } from '@playwright/test'
import { login } from './login'

test('works entirely from the local JAR', async ({ page, baseURL }) => {
  const external: string[] = []
  const failures: string[] = []
  page.on('pageerror', error => failures.push(error.message))
  await page.route('**/*', route => {
    const url = new URL(route.request().url())
    if (url.origin === new URL(baseURL!).origin) return route.continue()
    external.push(url.origin)
    return route.abort()
  })
  await login(page)
  const button = (name: string) => page.getByRole('button', { name, exact: true })
  const name = 'Offline ' + crypto.randomUUID()
  await page.locator('.utilities summary').click()
  await button('Cinematic Flow').click()
  await button('New graph').click()
  await page.getByLabel('Graph name').fill(name)
  await button('output').click()
  await button('Add connection').click()
  await button('Save graph').click()
  await expect(page.locator('.graph-editor')).toHaveCount(0)
  await page.locator('.theme').click()
  await button('Cinematic Flow').click()
  await button(name).click()
  await expect(page.locator('canvas[data-engine=cinematic-flow]')).toBeVisible()
  await button('Play').click()
  await button('Pause').click()
  await button('Reset').click()
  await expect(page.locator('iframe')).toHaveCount(0)
  await button('Cancel').click()
  await expect(page.locator('canvas')).toHaveCount(0)
  expect(external).toEqual([])
  expect(failures).toEqual([])
})
