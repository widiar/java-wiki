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
