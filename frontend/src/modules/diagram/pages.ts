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
