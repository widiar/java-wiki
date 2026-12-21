export interface Preview { name: string; id: string }
export interface ExportedPage { name: string; file: File }

/** Page names and ids of a draw.io file; multi-page files need unique page ids. */
export function diagramPages(xml: string) {
  const doc = new DOMParser().parseFromString(xml, 'application/xml')
  if (!['mxfile', 'mxGraphModel'].includes(doc.documentElement.tagName)) throw new Error('Invalid diagram')
  const pages = Array.from(doc.querySelectorAll('mxfile > diagram'), (page, i) => ({
    name: page.getAttribute('name')?.trim() || 'Page ' + (i + 1),
    id: page.getAttribute('id'),
  }))
  if (pages.length > 1 && (pages.some(page => !page.id) || new Set(pages.map(p => p.id)).size !== pages.length)) {
    throw new Error('Missing or duplicate page ID')
  }
  return pages
}

// The SVG exporter renders the active page, ignoring pageId. Give it one sheet at a time.
export function svgSheets(xml: string) {
  const root = new DOMParser().parseFromString(xml, 'application/xml').documentElement
  const sheets = root.querySelectorAll('mxfile > diagram')
  if (sheets.length < 2) return [xml]
  return Array.from(sheets, sheet => {
    const wrapper = root.cloneNode(false)
    wrapper.appendChild(sheet.cloneNode(true))
    return new XMLSerializer().serializeToString(wrapper)
  })
}

// Mirror the server's image-only rules while the editor can still export a PNG.
export function svgFile(data: string) {
  const doc = new DOMParser().parseFromString(data, 'image/svg+xml')
  const root = doc.documentElement
  if (root.localName !== 'svg' || root.namespaceURI !== 'http://www.w3.org/2000/svg' ||
      root.hasAttribute('content') || doc.doctype) throw new Error('Invalid SVG')
  const blocked = new Set(['script', 'iframe', 'object', 'embed', 'link', 'meta', 'base', 'form',
    'animate', 'animatetransform', 'animatemotion', 'set'])
  function validate(element: Element, depth: number) {
    const tag = element.localName.toLowerCase()
    if (depth > 128 || blocked.has(tag)) throw new Error('Unsupported SVG element')
    for (const attr of Array.from(element.attributes)) {
      const name = attr.localName.toLowerCase()
      if (name.startsWith('on')) throw new Error('Active SVG')
      if (name === 'href' || name === 'src') {
        // Draw.io adds documentation links to some labels.
        if (tag === 'a') element.removeAttributeNode(attr)
        else if (!/^(#|data:image\/)/i.test(attr.value.trim())) throw new Error('External resource')
      }
    }
    for (const child of element.children) validate(child, depth + 1)
  }
  validate(root, 1)
  return new File([new XMLSerializer().serializeToString(root)], 'diagram.svg', { type: 'image/svg+xml' })
}
