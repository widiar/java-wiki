import { ref, watch, type Ref } from 'vue'
import type { Graph, Group } from './graphModel'

export function graphHistory(graph: Ref<Graph>) {
  const previous = ref<string[]>([])
  const next = ref<string[]>([])
  let current = JSON.stringify(graph.value)
  watch(graph, value => {
    const snapshot = JSON.stringify(value)
    if (snapshot === current) return
    previous.value.push(current)
    if (previous.value.length > 50) previous.value.shift()
    current = snapshot
    next.value = []
  }, { deep: true })
  function restore(from: string[], to: string[]) {
    const snapshot = from.pop()
    if (!snapshot) return
    to.push(current)
    current = snapshot
    graph.value = JSON.parse(snapshot)
  }
  return { previous, next, undo: () => restore(previous.value, next.value), redo: () => restore(next.value, previous.value) }
}

export function moveGroup(graph: Graph, group: Group, dx: number, dy: number) {
  const members = new Set(group.nodeIds)
  for (const node of graph.nodes) if (members.has(node.id)) {
    node.x += dx
    node.y += dy
  }
}
