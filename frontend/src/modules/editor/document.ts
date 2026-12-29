import { Infrastructure } from './infrastructure'
import { GraphBlock, type GraphActions } from '../cinematic-flow/GraphBlock'
import { LinkCard, type CardActions } from './linkCard'
import { blockExtensions } from './blocks'
import type { draftFiles } from './images'
import { TeamsLink } from '../teams-link/teams'

export function documentExtensions(images: ReturnType<typeof draftFiles>, publicOnly = false, actions?: GraphActions, cards?: CardActions) {
  return [
    ...blockExtensions(actions?.enabled, publicOnly), images.extension, images.diagram.configure({ editing: actions?.enabled }),
    images.excalidraw.configure({ editing: actions?.enabled }), TeamsLink,
    Infrastructure.configure({ publicOnly, editing: actions?.enabled }),
    LinkCard.configure({ actions: cards }), GraphBlock.configure({ publicOnly, actions }),
  ]
}

import { PencilRuler, Server, Workflow, Network, FileSymlink, PanelsTopLeft } from '@lucide/vue'
type Action = () => void
export function insertionActions(callbacks: { teams: Action; diagram: Action; excalidraw?: Action; graph?: Action; card?: Action; infrastructure?: Action }) {
  return [
    ...(callbacks.infrastructure ? [{ label: 'Infrastructure card', icon: Server, run: callbacks.infrastructure }] : []),
    ...(callbacks.card ? [{ label: 'Link card', icon: PanelsTopLeft, run: callbacks.card }] : []),
    { label: 'Teams link', icon: FileSymlink, run: callbacks.teams },
    { label: 'Draw.io', icon: Workflow, run: callbacks.diagram },
    ...(callbacks.excalidraw ? [{ label: 'Excalidraw', icon: PencilRuler, run: callbacks.excalidraw }] : []),
    ...(callbacks.graph ? [{ label: 'Cinematic Flow', icon: Network, run: callbacks.graph }] : []),
  ]
}
