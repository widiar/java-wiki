import { expect, it } from 'vitest'
import { readDiagram, parseXml, FILE_LIMIT } from '../../src/modules/cinematic-flow/converter/readDiagram'
import { mapCells } from '../../src/modules/cinematic-flow/converter/mapCells'

const xml = '<mxGraphModel><root><mxCell id="n" vertex="1" value="Start"/></root></mxGraphModel>'
it('converts plain models and uncompressed files with the same data', () => {
  for (const input of [xml, '<mxfile><diagram>' + xml + '</diagram></mxfile>']) {
    expect(mapCells(readDiagram(input)[0].model!).graph.nodes[0].label).toBe('Start')
  }
})
it('bounds XML size, depth and element count and rejects dangerous or empty content', () => {
  for (const invalid of ['', '<x>', '<!DOCTYPE x>' + xml, '<x/>', xml.padEnd(FILE_LIMIT + 1)]) {
    expect(() => readDiagram(invalid)).toThrow()
  }
  expect(readDiagram(xml.padEnd(FILE_LIMIT))).toHaveLength(1)
  expect(() => parseXml('<a>'.repeat(65) + '</a>'.repeat(65))).toThrow()
  expect(() => parseXml('<a>' + '<b/>'.repeat(20000) + '</a>')).toThrow()
})

import { deflateRawSync } from 'node:zlib'
import { decodePage } from '../../src/modules/cinematic-flow/converter/decodePage'
it('only expands the selected page and enforces the inflated limit', async () => {
  const data = deflateRawSync(encodeURIComponent(xml)).toString('base64')
  const pages = readDiagram('<mxfile><diagram>bad</diagram><diagram name="Next">' + data + '</diagram></mxfile>')
  expect(pages.map(p => p.name)).toEqual(['Page 1','Next'])
  const model = await decodePage(pages[1])
  expect(mapCells(model).graph.nodes[0].label).toBe('Start')
  await expect(decodePage(pages[0])).rejects.toThrow()
  await expect(decodePage(pages[1], 16)).rejects.toThrow(/limit/)
  await expect(decodePage({ name: 'Broken', compressed: '!!' })).rejects.toThrow()
})
