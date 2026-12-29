// Draws, applies, saves and reopens an Excalidraw block in Page.vue with no server or internet.
import console from 'node:console'
import assert from 'node:assert/strict'
import { Buffer } from 'node:buffer'
import { mkdirSync, mkdtempSync, rmSync } from 'node:fs'
import { resolve, sep } from 'node:path'
import process from 'node:process'
import { fileURLToPath, URL } from 'node:url'
import { chromium } from 'playwright'
import { build } from 'vite'

const root = fileURLToPath(new URL('../../', import.meta.url))
const target = resolve(root, '../target')
mkdirSync(target, { recursive: true })
const temp = mkdtempSync(resolve(target, 'excalidraw-test-'))
const origin = 'http://localhost:8080'
const external = []
const missing = []
const errors = []
let saved = ''
const browser = await chromium.launch()
try {
  await build({ root, logLevel: 'error', build: { outDir: temp, emptyOutDir: true,
    rollupOptions: { input: resolve(root, 'tests/offline/excalidraw.html') } } })
  const page = await browser.newPage({ viewport: { width: 1280, height: 800 } })
  page.setDefaultTimeout(10000)
  page.on('pageerror', error => errors.push(error.message))
  await page.route('**/*', async route => {
    const request = route.request()
    const url = new URL(request.url())
    if (url.origin !== origin) { external.push(url.href); return route.abort() }
    if (url.pathname.startsWith('/api/')) {
      if (request.method() !== 'GET') saved = (request.postDataBuffer() ?? Buffer.alloc(0)).toString()
      return route.fulfill({ status: request.method() === 'GET' ? 200 : 400, json: { token: 't', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' } })
    }
    const file = resolve(temp, '.' + (url.pathname === '/' ? '/tests/offline/excalidraw.html' : url.pathname))
    if (!file.startsWith(temp + sep)) return route.abort()
    try { await route.fulfill({ path: file }) } catch { missing.push(url.pathname); await route.fulfill({ status: 404, body: '' }) }
  })
  await page.goto(origin)
  assert.ok(!(await page.evaluate(() => globalThis.performance.getEntriesByType('resource').some(r => /mount-/.test(r.name)))), 'Readers must not load the editor')
  await page.getByRole('button', { name: 'Edit', exact: true }).first().click()
  await page.getByRole('button', { name: 'Excalidraw', exact: true }).click()
  const dialog = page.getByRole('dialog', { name: 'Excalidraw' })
  const apply = dialog.locator('[data-apply]')
  await dialog.locator('[data-apply]:enabled').waitFor()
  await apply.click()
  await dialog.getByText('Draw something first.').waitFor()

  // Applying moved the focus to the button.
  await dialog.locator('canvas.interactive').click({ position: { x: 300, y: 500 } })
  await page.keyboard.press('r')
  await page.mouse.move(400, 300)
  await page.mouse.down()
  await page.mouse.move(700, 420, { steps: 5 })
  await page.mouse.up()
  await page.keyboard.press('Enter')
  await page.keyboard.type('Halo DMS')
  await page.keyboard.press('Escape')
  await page.keyboard.press('Escape')
  assert.ok(await dialog.isVisible(), 'Escape must not discard the drawing')
  assert.equal(await dialog.locator('[data-testid="toolbar-image"]').count(), 0)

  await page.evaluate(() => {
    const data = new globalThis.DataTransfer()
    data.items.add(new globalThis.File([Uint8Array.from([137, 80, 78, 71])], 'a.png', { type: 'image/png' }))
    globalThis.document.dispatchEvent(new globalThis.ClipboardEvent('paste', { clipboardData: data, bubbles: true }))
  })
  // Excalidraw's own dialogs open in body and must stay usable.
  const refused = page.getByRole('dialog').filter({ hasText: 'Images are disabled.' })
  await refused.waitFor()
  await refused.locator('.Modal__background').click({ position: { x: 20, y: 200 } })
  await refused.waitFor({ state: 'detached' })
  if (process.env.SHOTS) await page.screenshot({ path: process.env.SHOTS + '/editor.png' })
  await apply.click()
  await dialog.waitFor({ state: 'detached' })
  assert.equal(await page.evaluate(() => globalThis.document.getElementById('app').inert), false)
  const image = page.locator('figure.diagram img')
  await image.evaluate(el => el.decode())
  if (process.env.SHOTS) await page.screenshot({ path: process.env.SHOTS + '/page.png' })
  const svg = await image.evaluate(async el => (await globalThis.fetch(el.src)).text())
  assert.match(svg, /Halo DMS/)
  assert.match(svg, /data:font/)

  await image.click()
  await dialog.locator('[data-apply]:enabled').waitFor()
  // Chinese text has no bundled font and must not reach for the CDN.
  await page.keyboard.press('t')
  await page.mouse.click(400, 600)
  await page.keyboard.type('你好')
  await page.keyboard.press('Escape')
  await apply.click()
  await dialog.waitFor({ state: 'detached' })
  assert.equal(await page.locator('figure.diagram').count(), 1)
  await page.getByRole('button', { name: 'Save', exact: true }).first().click()
  await page.waitForTimeout(500)
  const node = JSON.parse(saved.match(/\{"title.*\}|\{"content.*\}|\{"modified.*\}|\{"visibility.*\}/)[0]).content.content.find(n => n.type === 'excalidraw')
  const scene = JSON.parse(node.attrs.scene)
  assert.deepEqual(scene.elements.map(e => e.type), ['rectangle', 'text', 'text'])
  assert.deepEqual(scene.files, {})
  assert.match(node.attrs.id, /^draft-svg-/)
  assert.ok(saved.includes('name="' + node.attrs.id + '"'))
  assert.deepEqual(external, [])
  assert.ok(missing.every(path => path.includes('/Xiaolai/') || path === '/favicon.ico'), missing.join())
  assert.deepEqual(errors, [])
  console.log('Excalidraw offline OK. Preview bytes:', svg.length, 'missing fonts:', missing.length)
} finally {
  await browser.close()
  rmSync(temp, { recursive: true, force: true })
}
