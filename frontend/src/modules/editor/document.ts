import { extensions } from './blocks'
import type { draftFiles } from './images'
import { TeamsLink } from '../teams-link/teams'

export function documentExtensions(images: ReturnType<typeof draftFiles>) {
  return [...extensions, images.extension, images.diagram, TeamsLink]
}
