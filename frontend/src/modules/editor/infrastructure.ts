import { Node } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import InfrastructureView from './InfrastructureView.vue'

export type ServerData = { id: string; env: string; host: string; ip: string; port: string; database: string; notes: string }
export const fields = ['username', 'password'] as const
export type Credential = {
  label: string; ids: string[]; usernameShared: boolean; passwordShared: boolean
  username: Record<string, string>; password: Record<string, string>
}
export type InfrastructureData = { title: string; servers: ServerData[]; accounts: Credential[] }

export function server(id: string): ServerData {
  return { id, env: '', host: '', ip: '', port: '', database: '', notes: '' }
}

export function shared(account: Credential) {
  return account.ids.length > 1 && account.usernameShared && account.passwordShared
}

// Never serialize secrets into clipboard HTML or node attributes in the DOM.
export const Infrastructure = Node.create<{ publicOnly: boolean; editing?: () => boolean }>({
  name: 'infrastructure', group: 'block', atom: true,
  addOptions: () => ({ publicOnly: true }),
  addAttributes: () => ({
    title: { default: '', rendered: false }, servers: { default: [], rendered: false }, accounts: { default: [], rendered: false },
  }),
  renderHTML: ({ node }) => ['div', {}, String(node.attrs.title)],
  addNodeView: () => VueNodeViewRenderer(InfrastructureView),
})
