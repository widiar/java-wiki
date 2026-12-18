import { expect, test } from '@playwright/test'
import { login } from './login'

test('public pages and linked images follow visibility and Restore', async ({ page, browser, baseURL }) => {
  await login(page)
  const guest = await browser.newPage({ baseURL })
  const title = 'Visibility ' + crypto.randomUUID()
  async function write(path: string, data: object, method = 'POST') {
    const { header, token } = await (await page.request.get('/api/csrf')).json()
    const res = await page.request.fetch('/api/' + path, { data, method, headers: { [header]: token } })
    expect(res.ok()).toBeTruthy()
    return res
  }
  const space = (await (await write('spaces', { name: title })).json()).id
  const parent = await (await write('pages', { space, title: 'Private ' + title })).json()
  const id = await (await write('pages', { space, parent, title })).json()
  const url = '/#page-' + id
  await guest.goto(url)
  await expect(guest.getByRole('alert')).toBeVisible()
  await page.goto(url)
  await page.getByRole('button', { name: 'Edit', exact: true }).click()
  await page.getByRole('button', { name: 'Publish to public' }).click()
  const png = await page.evaluate(() => document.createElement('canvas').toDataURL().split(',')[1]!)
  await page.locator('input[type=file]').setInputFiles({ name: 'example.png', mimeType: 'image/png', buffer: Buffer.from(png, 'base64') })
  await page.locator('[data-save]').click()
  await expect(page.locator('.tiptap img')).toHaveAttribute('src', /^\/api\/images/)
  const src = (await page.locator('.tiptap img').getAttribute('src'))!
  await guest.reload()
  await expect(guest.getByRole('heading', { name: title, exact: true }).last()).toBeVisible()
  await expect(guest.getByText('Private ' + title)).toHaveCount(0)
  expect((await guest.request.get(src)).status()).toBe(200)
  await write('spaces/' + space, {}, 'DELETE')
  expect((await guest.request.get(src)).status()).toBe(404)
  expect((await guest.request.get('/api/public/pages/' + id)).status()).toBe(404)
  await write('spaces/' + space + '/restore', {})
  expect((await guest.request.get('/api/public/pages/' + id)).status()).toBe(200)
  expect((await guest.request.get('/api/public/pages/' + parent)).status()).toBe(404)
  expect((await guest.request.get(src)).status()).toBe(200)
  await write('pages/' + id, {}, 'DELETE')
  expect((await guest.request.get(src)).status()).toBe(404)
  await write('trash/' + id + '/restore', {})
  expect((await guest.request.get('api/public/pages/' + id)).status()).toBe(404)
  await page.reload()
  await page.getByRole('button', { name: 'Edit', exact: true }).click()
  await expect(page.locator('.visibility-state')).toHaveText('Private')
  await page.getByRole('button', { name: 'Publish to public' }).click()
  await page.locator('[data-save]').click()
  await expect(page.locator('[data-save]')).toHaveCount(0)
  expect((await guest.request.get(src)).status()).toBe(200)
  await guest.close()
})
