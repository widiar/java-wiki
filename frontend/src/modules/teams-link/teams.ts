import { Node } from '@tiptap/core'

/** Returns `raw` only for an https Teams or SharePoint URL (same rule as the server), else null. */
export function teamsUrl(raw: string) {
  try {
    const url = new URL(raw)
    if (url.protocol !== 'https:' || url.username || url.password || url.port) return null
    if (['teams.microsoft.com', 'teams.cloud.microsoft'].includes(url.hostname)
        || url.hostname.endsWith('.sharepoint.com')) return raw
  } catch { return null }
  return null
}

export const TeamsLink = Node.create({
  name: 'teamsLink', group: 'block', atom: true,
  addAttributes: () => ({ url: { default: '' }, label: { default: '' } }),
  renderHTML({ node }) {
    const href = teamsUrl(node.attrs.url)
    if (!href) return ['p', 'Invalid link']
    return ['a', { class: 'teams-card', href, target: '_blank', rel: 'noopener noreferrer' },
      ['strong', {}, String(node.attrs.label)], ['small', {}, 'Microsoft 365 ↗']]
  },
})
