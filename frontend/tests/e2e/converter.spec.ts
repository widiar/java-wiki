import { expect, test } from '@playwright/test'
import { login } from './login'

test('previewing a file never replaces an existing graph', async ({ page }) => {
  await login(page)
  const button = (name: string) => page.getByRole('button', { name, exact: true })
  await page.locator('.utilities summary').click()
  await button('Cinematic Flow').click()
  await button('Import draw.io').click()
  const xml = '<mxfile><diagram name="Example"><mxGraphModel><root><mxCell id="1" vertex="1" value="Service"/></root></mxGraphModel></diagram></mxfile>'
  await page.getByLabel('Diagram file').setInputFiles({ name: 'demo.drawio', mimeType: 'application/xml', buffer: Buffer.from(xml) })
  await button('Preview').click()
  await expect(page.locator('.import-report')).toContainText('1 nodes')
  await expect(page.locator('.properties').getByLabel('Label', { exact: true })).toHaveValue('Service')
  await button('Cancel').click()
  const name = 'Converted ' + crypto.randomUUID()
  await button('Import draw.io').click()
  await page.getByLabel('Diagram file').setInputFiles({ name: 'diagram.xml', mimeType: 'application/xml', buffer: Buffer.from(xml) })
  await button('Preview').click()
  await page.getByLabel('Graph name').fill(name)
  const saving = page.waitForResponse(r => r.url().endsWith('/graphs') && r.request().method() === 'POST')
  await button('Save graph').click()
  expect((await saving).ok()).toBeTruthy()
  await button('Cinematic Flow').click()
  await expect(button(name)).toBeVisible()
})
