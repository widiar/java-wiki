export const FILE_LIMIT = 5 * 1024 * 1024
export const EXPANDED_LIMIT = 20 * 1024 * 1024
export type Diagram = { name: string; model?: Element; compressed?: string }

/**
 * Parses untrusted draw.io XML safely: no DOCTYPE/entities, and at most 20,000 elements and
 * 64 levels deep. The limits are checked with a regex scan before parsing, then again on the
 * real DOM.
 */
export function parseXml(source: string): Element {
  if (!source.trim() || /<!DOCTYPE|<!ENTITY|<\?xml-stylesheet/i.test(source)) throw new Error('Unsupported XML.')
  // Bound the work before constructing a DOM. Literal < is invalid in XML attributes.
  const tags = source.replace(/<!--[\s\S]*?-->|<!\[CDATA\[[\s\S]*?\]\]>/g, '')
  let depth = 0
  let count = 0
  for (const match of tags.matchAll(/<(\/)?[\w:.-](?:[^<>"']|"[^"]*"|'[^']*')*>/g)) {
    if (match[1]) depth--
    else {
      if (++count > 20000 || ++depth > 64) throw new Error('Diagram exceeds XML complexity limits.')
      if (match[0].endsWith('/>')) depth--
    }
  }
  const doc = new DOMParser().parseFromString(source, 'application/xml')
  if (doc.querySelector('parsererror')) throw new Error('Invalid diagram XML.')
  const stack: [Element, number][] = [[doc.documentElement, 1]]
  count = 0
  while (stack.length) {
    const [node, level] = stack.pop()!
    if (++count > 20000 || level > 64) throw new Error('Diagram exceeds XML complexity limits.')
    for (let child = node.firstElementChild; child; child = child.nextElementSibling) stack.push([child, level + 1])
  }
  return doc.documentElement
}

/**
 * Splits a draw.io file (max 5 MiB) into pages. A page holds either a plain model or a
 * compressed string that decodePage expands later. A bare mxGraphModel counts as one page.
 */
export function readDiagram(xml: string): Diagram[] {
  if (new TextEncoder().encode(xml).length > FILE_LIMIT) throw new Error('Diagram exceeds 5 MiB.')
  const root = parseXml(xml)
  if (root.tagName === 'mxGraphModel') return [{ name: 'Page 1', model: root }]
  if (root.tagName !== 'mxfile') throw new Error('Expected a draw.io file.')
  const pages = Array.from(root.children).filter(el => el.tagName === 'diagram')
  if (!pages.length) throw new Error('This file contains no diagram pages.')
  return pages.map((el, i) => ({
    name: el.getAttribute('name') || 'Page ' + (i + 1),
    model: el.firstElementChild?.tagName === 'mxGraphModel' ? el.firstElementChild : undefined,
    compressed: el.firstElementChild ? undefined : el.textContent?.trim(),
  }))
}
