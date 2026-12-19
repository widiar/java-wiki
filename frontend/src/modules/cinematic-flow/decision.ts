import type { Edge, Port } from './graphModel'

/** Reads an exit label such as "Yes", "(Tidak)" or "1" as a success/failure branch. */
export function labelBranch(text: string) {
  const token = text.trim().replace(/^\((.*)\)$/, '$1').trim().toLowerCase()
  if (['y','yes','true','success','ya','benar','1'].includes(token)) return 'success'
  if (['n','no','false','failure','tidak','salah','0'].includes(token)) return 'failure'
}

/** Default exits of a decision node: right = success, bottom = failure. */
export function portBranch(port: Port) {
  if (port === 'right') return 'success'
  if (port === 'bottom') return 'failure'
}

// Older graphs used "always" for every connector, including decision exits.
/** Branch of an edge leaving a decision node; undefined means it is taken in both cases. */
export function decisionBranch(edge: Edge) {
  if (edge.branch === 'both') return undefined
  if (edge.branch === 'success' || edge.branch === 'failure') return edge.branch
  return labelBranch(edge.label) ?? portBranch(edge.fromPort)
}
