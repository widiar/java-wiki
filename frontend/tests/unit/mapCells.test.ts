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

import { schedule } from '../../src/modules/cinematic-flow/simulation'

it('keeps draw.io edge labels on their connectors and routes the decision on click and Play', () => {
  const { graph, warnings } = convert(`
    <mxCell id="a" vertex="1" value="Proc 1"><mxGeometry x="10" y="20" width="120" height="60"/></mxCell>
    <mxCell id="b" vertex="1" value="cond" style="rhombus;"><mxGeometry x="195" y="10" width="80" height="80"/></mxCell>
    <mxCell id="c" vertex="1" value="Proc 2"><mxGeometry x="340" y="20" width="120" height="60"/></mxCell>
    <mxCell id="d" vertex="1" value="Proc 3"><mxGeometry x="175" y="130" width="120" height="60"/></mxCell>
    <mxCell id="in" edge="1" source="a" target="b"/>
    <mxCell id="yes" edge="1" source="b" target="c" value="(y)"/>
    <mxCell id="note" vertex="1" parent="no" style="edgeLabel;html=1;" value="&lt;b&gt;(n)&lt;/b&gt;"><mxGeometry relative="1"/></mxCell>
    <mxCell id="no" edge="1" source="b" target="d"/>`)
  expect(graph.nodes.map(n => n.label)).toEqual(['Proc 1','cond','Proc 2','Proc 3'])
  expect(warnings).toEqual([])
  expect(graph.edges[1]).toMatchObject({ label: '(y)', branch: 'success', fromPort: 'right', toPort: 'left' })
  expect(graph.edges[2]).toMatchObject({ label: '(n)', branch: 'failure', fromPort: 'bottom', toPort: 'top' })
  for (const value of [false, true]) {
    graph.nodes[1].condition = value
    const target = value ? 'c' : 'd'
    expect(schedule(graph, 'success', 'b').map(s => s.edge.to)).toEqual([target])
    expect(schedule(graph, 'failure').map(s => s.edge.to)).toEqual(['b', target])
  }
})
