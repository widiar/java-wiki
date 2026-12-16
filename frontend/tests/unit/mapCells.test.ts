import { expect, it } from 'vitest'
import { mapCells } from '../../src/modules/cinematic-flow/converter/mapCells'
import { parseXml } from '../../src/modules/cinematic-flow/converter/readDiagram'

function convert(xml: string) {
  return mapCells(parseXml('<mxGraphModel><root>' + xml + '</root></mxGraphModel>'))
}

it('preserves relative group geometry and directed ports without duplicate IDs', () => {
  const { graph } = convert(`
    <mxCell id="g" style="group;" vertex="1"><mxGeometry x="10" y="20" /></mxCell>
    <mxCell id="sub" parent="g" style="group;" vertex="1"><mxGeometry x="20" y="30" /></mxCell>
    <mxCell id="a" parent="sub" style="ellipse;" vertex="1"><mxGeometry x="9" y="4" width="90" height="40"/></mxCell>
    <mxCell id="b" style="rhombus;" vertex="1"/>
    <mxCell id="c" style="shape=cylinder3;" vertex="1"/>
    <mxCell id="d" style="ellipse;" vertex="1"/>
    <mxCell id="e" source="a" target="b" edge="1" value="Check" style="exitY=1;entryY=0;"/>
    <mxCell id="f" source="b" target="c" edge="1"/>
    <mxCell id="h" source="c" target="d" edge="1"/>`)
  expect(graph.nodes.map(n => n.type)).toEqual(['input','conditional','database','output'])
  expect(graph.nodes[0]).toMatchObject({ x: 39, y: 54, width: 90, height: 40 })
  expect(graph.edges[0]).toMatchObject({ from: 'a', to: 'b', label: 'Check', fromPort: 'bottom', toPort: 'top' })
  expect(graph.groups.map(g => g.nodeIds)).toEqual([['a'],['a']])
  expect(() => convert('<mxCell vertex="1" id="a"/><mxCell vertex="1" id="a"/>')).toThrow()
})

it('flags ambiguous or unsupported elements and keeps text without fetching resources', () => {
  const result = convert(`
    <mxCell vertex="1" id="a" style="ellipse;" value="&lt;b&gt;Name&lt;/b&gt;"/>
    <mxCell vertex="1" id="b" style="shape=image;image=https://invalid.example/i.svg" value="Name"/>
    <mxCell vertex="1" id="c" style="rhombus;"/>
    <mxCell edge="1" id="d" source="c" target="b" value="Maybe"/>
    <mxCell edge="1" id="e" source="a"/>`)
  expect(result.graph.nodes[1]).toMatchObject({ label: 'Name', type: 'process' })
  expect(result.graph.edges).toHaveLength(1)
  expect(result.graph.edges[0].branch).toBe('always')
  expect(JSON.stringify(result.graph)).not.toContain('https:')
  for (const id of ['b','d','e']) expect(result.warnings.some(w => w.includes('[' + id + ']'))).toBe(true)
  expect(convert('<mxCell id="x" vertex="1" style="ellipse"/>').warnings[0]).toContain('[x]')
})
