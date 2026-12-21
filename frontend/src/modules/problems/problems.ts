import { uuid } from '../../shared/uuid'

export type ProblemStep = {
  text: string
  images: string[]
}

export type ProblemItem = {
  id: number
  date: string
  title: string
  category: string
  explanation: string
  explanationImages: string[]
  pic: string
  steps: ProblemStep[]
  createdBy: string
  updatedAt: string
}

export type SaveProblem = {
  date: string
  title: string
  category: string
  explanation: string
  explanationImages: string[]
  pic: string
  steps: ProblemStep[]
}

export type ProblemImportCandidate = {
  rowIndex: number
  date: string
  title: string
  category: string
  explanation: string
  pic: string
  steps: string[]
}

export type ProblemImportConflict = {
  rowIndex: number
  existingId: number
  date: string
  title: string
  existingCategory: string
  incomingCategory: string
  existingPic: string
  incomingPic: string
  existingStepCount: number
  incomingStepCount: number
  existingHasImages: boolean
  existingExplanation: string
  incomingExplanation: string
}

export type ProblemImportDuplicate = {
  rowIndex: number
  firstRowIndex: number
  date: string
  title: string
}

export type ProblemImportPreview = {
  readyCount: number
  conflicts: ProblemImportConflict[]
  duplicatesInFile: ProblemImportDuplicate[]
}

export type ProblemImportResult = {
  inserted: number
  updated: number
  skipped: number
}

const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const MAX_IMAGE_BYTES = 5242880

export function clipboardImageFiles(event: ClipboardEvent): File[] {
  const items = event.clipboardData?.items
  if (!items) return []
  const files: File[] = []
  for (const item of Array.from(items)) {
    if (item.kind === 'file' && item.type.startsWith('image/')) {
      const file = item.getAsFile()
      if (file) files.push(file)
    }
  }
  return files
}

/** Tracks unsaved pasted/selected images for a problem form using `draft-<uuid>` keys. */
export function draftProblemFiles() {
  const files = new Map<string, File>()
  const urls = new Map<string, string>()

  function url(id: string): string {
    const file = files.get(id)
    if (!file) return '/api/images/' + id
    if (!urls.has(id)) urls.set(id, URL.createObjectURL(file))
    return urls.get(id)!
  }

  return {
    add(file: File): string {
      if (!ALLOWED_TYPES.includes(file.type) || file.size > MAX_IMAGE_BYTES) {
        throw new Error('Pilih gambar PNG, JPEG, atau WebP maksimal 5 MiB.')
      }
      const key = 'draft-' + uuid()
      files.set(key, file)
      return key
    },
    url,
    clear() {
      urls.forEach(value => URL.revokeObjectURL(value))
      urls.clear()
      files.clear()
    },
    prepare(problem: SaveProblem): FormData {
      const data = new FormData()
      data.set('problem', new Blob([JSON.stringify(problem)], { type: 'application/json' }))
      const referenced = new Set<string>([
        ...problem.explanationImages,
        ...problem.steps.flatMap(step => step.images),
      ])
      for (const key of referenced) {
        const file = files.get(key)
        if (file) data.set(key, file)
      }
      return data
    },
  }
}
