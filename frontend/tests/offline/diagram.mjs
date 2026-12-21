import console from "node:console"
import { chromium } from 'playwright'
import { build } from 'vite'
import { fileURLToPath, URL } from 'node:url'
import { resolve, sep } from 'node:path'
import { execFileSync } from 'node:child_process'
import { mkdtempSync, rmSync } from 'node:fs'
import assert from 'node:assert/strict'

const root = fileURLToPath(new URL('../../../', import.meta.url))
const temp = mkdtempSync(resolve(root, 'target/diagram-test-'))
const origin = 'http://localhost:8080'
const external = []
const missing = []
const browser = await chromium.launch({ args: ['--host-resolver-rules=MAP * ~NOTFOUND'] })
try {
  execFileSync('unzip', ['-q', resolve(root, 'target/dms.jar'), 'BOOT-INF/classes/static/drawio/*', '-d', temp])
  const assets = resolve(temp, 'BOOT-INF/classes/static')
  const result = await build({
    define: { 'process.env.NODE_ENV': JSON.stringify('production') },
    root: resolve(root, 'frontend'),
    build: {
      lib: { entry: resolve(root, 'frontend/tests/offline/dialog.ts'), formats: ['es'] },
      write: false,
    },
  })
  const css = result[0].output.find(item => item.type === 'asset' && item.fileName.endsWith('.css')).source
  const script = result[0].output.find(item => item.type === 'chunk').code
  const context = await browser.newContext({ serviceWorkers: 'block', viewport: { width: 1440, height: 1000 } })
  await context.routeWebSocket('**/*', socket => { external.push(socket.url()); socket.close() })
  await context.route('**/*', async route => {
    const url = new URL(route.request().url())
    if (url.origin !== origin) {
      external.push(url.origin)
      return route.abort()
    }
    if (url.pathname === '/') return route.fulfill({
      contentType: 'text/html',
      body: '<style>' + css + 'pre{display:none}dialog,iframe{width:94vw;height:80vh}</style><div id="root"></div><script type="module" src="/test.js"></script>',
    })
    if (url.pathname === '/test.js') return route.fulfill({ contentType: 'text/javascript', body: script })
    const file = resolve(assets, '.' + decodeURIComponent(url.pathname))
    if (!file.startsWith(assets + sep)) return route.abort()
    try { await route.fulfill({ path: file }) }
    catch { missing.push(url.pathname); await route.fulfill({ status: 404, body: '' }) }
  })
  const page = await context.newPage()
  page.on('pageerror', error => console.error(error.message))
  page.setDefaultTimeout(15000)
  await page.goto(origin)
  const frame = page.frameLocator('iframe')
  await frame.getByText('File', { exact: true }).first().waitFor()
  await page.locator('[data-apply]:enabled').waitFor()
  const canvas = frame.locator('.geDiagramContainer')
  await canvas.locator('svg').first().waitFor({ state: 'attached' })
  for (const i of [0, 1]) {
    const button = frame.locator('.geSidebar a.geItem').nth(i)
    await button.dragTo(canvas, { targetPosition: { x: 240 + i * 250, y: 200 }, steps: 20 })
    const shape = canvas.locator('svg rect[pointer-events="all"]').nth(i)
    await shape.dblclick()
    const label = canvas.locator('[contenteditable="true"]')
    await label.waitFor()
    await label.fill('DMS' + i)
    await label.press('Escape')
    await canvas.getByText('DMS' + i, { exact: true }).first().waitFor()
  }
  await page.locator('[data-apply]').click()
  await page.locator('pre').waitFor({ state: 'attached' })
  const saved = JSON.parse(await page.locator('pre').textContent())
  assert.match(saved.xml, /^<mx(file|GraphModel)/)
  assert.equal(saved.type, 'image/svg+xml')
  assert.ok(saved.size > 0)
  assert.match(saved.pages[0].svg, /DMS0/)
  await page.getByText('Reopen').click()
  for (const text of ['DMS0', 'DMS1']) await frame.getByText(text, { exact: true }).first().waitFor()
  await page.getByText('Cancel', { exact: true }).click()
  await page.getByText('Multiple pages').click()
  await canvas.getByText('Overview', { exact: true }).first().waitFor()
  await page.locator('[data-apply]').click()
  await page.locator('pre').waitFor({ state: 'attached' })
  const multi = JSON.parse(await page.locator('pre').textContent())
  assert.deepEqual(multi.pages.map(p => p.name), ['Overview', 'Details'])
  for (const p of multi.pages) assert.ok(p.svg.includes(p.name), p.svg)
  assert.notEqual(multi.pages[0].svg, multi.pages[1].svg)
  const stage = page.locator('.stage')
  const img = stage.locator('img')
  await img.evaluate(el => el.decode())
  assert.equal(await img.evaluate(el => el.currentSrc === el.src), true)
  await page.getByRole('button', { name: 'Zoom in' }).click()
  assert.equal(await page.locator('output').innerText(), '125%')
  const box = await stage.boundingBox()
  await page.mouse.move(box.x + 40, box.y + 30)
  await page.mouse.down()
  await page.mouse.move(box.x + 40, box.y + 20)
  await page.mouse.up()
  assert.ok(await img.evaluate(el => new globalThis.DOMMatrix(globalThis.getComputedStyle(el).transform).m42 < 0))
  await page.getByRole('button', { name: 'Details' }).click()
  assert.equal(await page.locator('output').innerText(), '100%')
  await stage.dispatchEvent('wheel', { deltaY: -100, ctrlKey: true })
  assert.notEqual(await page.locator('output').innerText(), '100%')
  await page.getByRole('button', { name: 'Fit diagram' }).click()
  assert.equal(await page.locator('output').innerText(), '100%')
  await page.getByRole('button', { name: 'Fullscreen' }).click()
  await page.getByRole('button', { name: 'Exit fullscreen' }).click()
  await page.getByText('Test fallback').click()
  await canvas.getByText('Overview', { exact: true }).first().waitFor()
  await page.locator('[data-apply]').click()
  await page.locator('pre').waitFor({ state: 'attached' })
  const mixed = JSON.parse(await page.locator('pre').textContent())
  assert.deepEqual(mixed.pages.map(p => p.type), ['image/svg+xml', 'image/png'])
  await page.getByRole('button', { name: 'Details' }).click()
  await img.evaluate(el => el.decode())
  assert.ok(await img.evaluate(el => el.naturalWidth >= 350))
  assert.deepEqual(external, [])
  assert.deepEqual(missing, [])
  console.log('XML reopen OK, SVG bytes:', saved.size, 'external requests: 0')
} finally {
  await browser.close()
  rmSync(temp, { recursive: true, force: true })
}
