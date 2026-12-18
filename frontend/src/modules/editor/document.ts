import { GraphBlock, type GraphActions } from '../cinematic-flow/GraphBlock'
import { LinkCard, type CardActions } from './linkCard'
import { blockExtensions } from './blocks'
import type { draftFiles } from './images'
import { TeamsLink } from '../teams-link/teams'

export function documentExtensions(images: ReturnType<typeof draftFiles>, publicOnly = false, actions?: GraphActions, cards?: CardActions) {
  return [
    ...blockExtensions(actions?.enabled), images.extension, images.diagram, TeamsLink,
    LinkCard.configure({ actions: cards }), GraphBlock.configure({ publicOnly, actions }),
  ]
}

import { Workflow, Network, FileSymlink, PanelsTopLeft } from '@lucide/vue'
type Action = () => void
export function insertionActions(callbacks: { teams: Action; diagram: Action; graph?: Action; card?: Action }) {
  return [
    ...(callbacks.card ? [{ label: 'Link card', icon: PanelsTopLeft, run: callbacks.card }] : []),
    { label: 'Teams link', icon: FileSymlink, run: callbacks.teams },
    { label: 'Draw.io', icon: Workflow, run: callbacks.diagram },
    ...(callbacks.graph ? [{ label: 'Cinematic Flow', icon: Network, run: callbacks.graph }] : []),
  ]
}
