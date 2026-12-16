import { GraphBlock } from '../cinematic-flow/GraphBlock'
import { extensions } from './blocks'
import type { draftFiles } from './images'
import { TeamsLink } from '../teams-link/teams'

export function documentExtensions(images: ReturnType<typeof draftFiles>, publicOnly = false) {
  return [...extensions, images.extension, images.diagram, TeamsLink, GraphBlock.configure({ publicOnly })]
}

import { Workflow, Network, FileSymlink } from '@lucide/vue'
type Action = () => void
export function insertionActions(callbacks: { teams: Action; diagram: Action; graph?: Action }) {
  return [
    { label: 'Teams link', icon: FileSymlink, run: callbacks.teams },
    { label: 'Draw.io', icon: Workflow, run: callbacks.diagram },
    ...(callbacks.graph ? [{ label: 'Cinematic Flow', icon: Network, run: callbacks.graph }] : []),
  ]
}
