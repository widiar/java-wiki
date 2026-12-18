import { test, expect } from '@playwright/test'

for (const admin of [false, true]) {
  test('blur stays visible in both themes for ' + (admin ? 'admins' : 'guests'), async ({ page }) => {
    const text = admin ? 'Example secret' : '••••••••'
    const paragraph = { type: 'paragraph', content: [{ type: 'text', text, marks: [{ type: 'blur' }, { type: 'textStyle', attrs: { color: '#ffffff' } }] }] }
    const content = JSON.stringify({ type: 'doc', content: [
      paragraph, { type: 'callout', attrs: { color: '#194376' }, content: [paragraph] },
    ] })
    await page.route('**/api/**', route => {
      const path = new URL(route.request().url()).pathname
      if (path === '/api/session') return admin
        ? route.fulfill({ json: { username: 'test', role: 'ADMIN', mustChange: false } })
        : route.fulfill({ status: 401 })
      return route.fulfill({ json: path.endsWith('/pages/0')
        ? { id: 0, title: 'Home', author: '', modified: 'now', visibility: 'PUBLIC', content } : [] })
    })
    await page.addInitScript(() => {
      Object.defineProperty(navigator, 'clipboard', { value: {
        writeText: async (value: string) => { document.body.dataset.copied = value },
      } })
    })
    await page.goto('/')
    const copies = page.getByRole('button', { name: 'Copy hidden text' })
    await expect(page.locator('[data-blur]')).toHaveCount(2)
    await expect(copies).toHaveCount(admin ? 2 : 0)
    if (admin) {
      await copies.first().click()
      await expect(page.locator('body')).toHaveAttribute('data-copied', text)
      await expect(page.locator('[data-visible]')).toHaveCount(0)
    }
    for (const theme of ['light', 'dark']) {
      if (theme === 'dark') await page.getByRole('button', { name: 'Use dark theme' }).click()
      const marks = page.locator('[data-blur]')
      await expect(marks).toHaveCount(2)
      for (const mark of await marks.all()) {
        await expect(mark).not.toHaveCSS('background-color', 'rgba(0, 0, 0, 0)')
        await expect(mark).not.toHaveCSS('text-shadow', 'none')
        await mark.click()
        if (admin) {
          await expect(mark).toHaveCSS('text-shadow', 'none')
          const ink = theme === 'light' ? 'rgb(28, 48, 74)' : 'rgb(230, 239, 252)'
          await expect(mark).toHaveCSS('color', ink)
          await expect(mark.locator('span')).toHaveCSS('color', ink)
          await expect(mark).toHaveCSS('background-color', theme === 'light' ? 'rgb(255, 255, 255)' : 'rgb(18, 27, 41)')
          await mark.press('Enter')
          await expect(page.getByText('Unsaved changes')).toHaveCount(0)
        } else {
          await expect(page.getByText('Admin access required')).toBeVisible()
          await page.keyboard.press('Escape')
        }
        await expect(mark).not.toHaveCSS('text-shadow', 'none')
      }
    }
  })
}
