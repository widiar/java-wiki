import type { Edge, Port } from './graphModel'

export function labelBranch(text: string) {
  const token = text.trim().replace(/^\((.*)\)$/, '$1').trim().toLowerCase()
  if (['y','yes','true','success','ya','benar','1'].includes(token)) return 'success'
  if (['n','no','false','failure','tidak','salah','0'].includes(token)) return 'failure'
}

export function portBranch(port: Port) {
  if (port === 'right') return 'success'
  if (port === 'bottom') return 'failure'
}

// Older graphs used "always" for every connector, including decision exits.
export function decisionBranch(edge: Edge) {
  if (edge.branch === 'both') return undefined
  if (edge.branch === 'success' || edge.branch === 'failure') return edge.branch
  return labelBranch(edge.label) ?? portBranch(edge.fromPort)
}
