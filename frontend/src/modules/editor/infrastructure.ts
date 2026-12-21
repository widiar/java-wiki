import { Server, Database, Network } from '@lucide/vue'
import { Node } from '@tiptap/core'
import { VueNodeViewRenderer } from '@tiptap/vue-3'
import InfrastructureView from './InfrastructureView.vue'

export type ServerData = { id: string; active?: boolean; env: string; host: string; ip: string; dns?: string; port: string; notes: string; customFields?: { label: string; value: string }[] }
export const fields = ['username', 'password'] as const
export type Credential = {
  label: string; ids: string[]; usernameShared: boolean; passwordShared: boolean; noPassword?: boolean
  username: Record<string, string>; password: Record<string, string>
}
export const infrastructureIcons = { Server, Database, Messaging: Network }
export type InfrastructureData = { showSsh?: boolean; icon?: keyof typeof infrastructureIcons; title: string; servers: ServerData[]; accounts: Credential[] }

export function server(id: string): ServerData {
  return { id, active: false, env: '', host: '', ip: '', dns: '', port: '', notes: '' }
}

// Never serialize secrets into clipboard HTML or node attributes in the DOM.
export const Infrastructure = Node.create<{ publicOnly: boolean; editing?: () => boolean }>({
  name: 'infrastructure', group: 'block', atom: true,
  addOptions: () => ({ publicOnly: true }),
  addAttributes: () => ({
    showSsh: { default: true, rendered: false },
    icon: { default: 'Server', rendered: false },
    title: { default: '', rendered: false }, servers: { default: [], rendered: false }, accounts: { default: [], rendered: false },
  }),
  renderHTML: ({ node }) => ['div', {}, String(node.attrs.title)],
  addNodeView: () => VueNodeViewRenderer(InfrastructureView),
})
