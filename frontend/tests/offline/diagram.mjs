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
      body: '<style>dialog,iframe{width:94vw;height:80vh}</style><div id="root"></div><script type="module" src="/test.js"></script>',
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
  await page.locator('output').waitFor()
  const saved = JSON.parse(await page.locator('output').innerText())
  assert.match(saved.xml, /^<mx(file|GraphModel)/)
  assert.equal(saved.type, 'image/png')
  assert.ok(saved.size > 0)
  await page.getByText('Reopen').click()
  for (const text of ['DMS0', 'DMS1']) await frame.getByText(text, { exact: true }).first().waitFor()
  await page.getByText('Cancel', { exact: true }).click()
  await page.getByText('Multiple pages').click()
  await canvas.getByText('Overview', { exact: true }).first().waitFor()
  await page.locator('[data-apply]').click()
  await page.locator('output').waitFor()
  const multi = JSON.parse(await page.locator('output').innerText())
  assert.deepEqual(multi.pages.map(p => p.name), ['Overview', 'Details'])
  assert.notEqual(multi.pages[0].bytes, multi.pages[1].bytes)
  assert.deepEqual(external, [])
  assert.deepEqual(missing, [])
  console.log('XML reopen OK, PNG bytes:', saved.size, 'external requests: 0')
} finally {
  await browser.close()
  rmSync(temp, { recursive: true, force: true })
}
