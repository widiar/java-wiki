import { expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { addNode, connect, newGraph } from '../../src/modules/cinematic-flow/graphModel'
import GraphPlayer from '../../src/modules/cinematic-flow/GraphPlayer.vue'

it('keeps playback local, with pause and reset independent of the definition', async () => {
  const graph = newGraph()
  connect(graph, graph.nodes[0].id, addNode(graph, 'output'))
  const json = JSON.stringify(graph)
  const player = () => mount(GraphPlayer, { props: { graph }, global: { stubs: { GraphCanvas: true } } })
  const first = player()
  const other = player()
  await first.get('[aria-label=Play]').trigger('click')
  expect(first.find('[aria-label=Pause]').exists()).toBe(true)
  expect(other.find('[aria-label=Play]').exists()).toBe(true)
  await first.get('[aria-label=Pause]').trigger('click')
  await first.get('[aria-label=Reset]').trigger('click')
  expect(first.find('[aria-label=Play]').exists()).toBe(true)
  expect(JSON.stringify(graph)).toBe(json)
  first.unmount()
  other.unmount()
})
