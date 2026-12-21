import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, expect, it, vi } from 'vitest'
import Problems from '../../src/modules/problems/Problems.vue'
import ProblemImportModal from '../../src/modules/problems/ProblemImportModal.vue'
import { parseProblemSheet, parseProblemWorkbook } from '../../src/modules/problems/problemExcel'
import { draftProblemFiles, type ProblemItem } from '../../src/modules/problems/problems'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', async importOriginal => ({
  ...await importOriginal<typeof import('../../src/modules/wiki/api')>(),
  api: vi.fn(),
}))

vi.mock('../../src/modules/problems/problemExcel', async importOriginal => {
  const actual = await importOriginal<typeof import('../../src/modules/problems/problemExcel')>()
  return { ...actual, parseProblemWorkbook: vi.fn() }
})

const sampleItems: ProblemItem[] = [
  {
    id: 1,
    date: '2026-12-18',
    title: 'Error backout EBS NullPointerException',
    category: 'EBS',
    explanation: 'stopRetryDate bernilai null',
    explanationImages: [],
    pic: 'IGN',
    steps: [
      { text: 'Minta data backout ke syso', images: [] },
      { text: 'Cek log Kibana getStopRetryDate()', images: [] },
    ],
    createdBy: 'admin',
    updatedAt: '2026-12-18T10:00:00Z',
  },
  {
    id: 2,
    date: '2026-12-10',
    title: 'Batch EOD timeout',
    category: 'Batch',
    explanation: 'Connection pool penuh',
    explanationImages: [],
    pic: 'MAW',
    steps: [{ text: 'Kill query blocking', images: [] }],
    createdBy: 'admin',
    updatedAt: '2026-12-10T10:00:00Z',
  },
]

beforeEach(() => {
  vi.resetAllMocks()
})

it('parses problem sheet with blank row 1, blank column A, and vertically merged solving rows', () => {
  const parsed = parseProblemSheet('Problems', [
    [null, null, null, null, null, null, null, null],
    [null, 'No', 'Tanggal', 'Problem', 'Category', 'Penjelasan Problem', 'Solving problem', 'PIC'],
    [null, 1, '2026/12/18', 'Error backout EBS', 'EBS', 'Data null', '1. Minta data ke syso', 'IGN'],
    [null, null, null, null, null, null, '2. Cek log Kibana', null],
    [null, 2, new Date(Date.UTC(2026, 11, 19)), 'Batch timeout', 'Batch', 'Timeout DB', 'Restart job', 'MAW'],
  ])
  expect(parsed.matchedHeaders).toBe(true)
  expect(parsed.errors).toEqual([])
  expect(parsed.items).toEqual([
    {
      rowIndex: 3,
      date: '2026-12-18',
      title: 'Error backout EBS',
      category: 'EBS',
      explanation: 'Data null',
      pic: 'IGN',
      steps: ['Minta data ke syso', 'Cek log Kibana'],
    },
    {
      rowIndex: 5,
      date: '2026-12-19',
      title: 'Batch timeout',
      category: 'Batch',
      explanation: 'Timeout DB',
      pic: 'MAW',
      steps: ['Restart job'],
    },
  ])
})

it('filters problems across full text and offers existing categories in datalist autocomplete', async () => {
  vi.mocked(api).mockResolvedValue(sampleItems)
  const view = mount(Problems)
  await flushPromises()
  expect(view.findAll('.problems-table tbody tr')).toHaveLength(2)

  await view.get('input[type=search]').setValue('getStopRetryDate')
  expect(view.findAll('.problems-table tbody tr')).toHaveLength(1)
  expect(view.text()).toContain('Error backout EBS NullPointerException')

  await view.get('.reset-btn').trigger('click')
  await view.get('.header-btns .primary').trigger('click')
  const options = view.findAll('#problem-category-list option').map(o => o.attributes('value'))
  expect(options).toEqual(['Batch', 'EBS'])
  view.unmount()
})

it('tracks only referenced draft images when preparing FormData', () => {
  const createUrl = vi.fn(() => 'blob:mock')
  const revokeUrl = vi.fn()
  const prevCreate = URL.createObjectURL
  const prevRevoke = URL.revokeObjectURL
  URL.createObjectURL = createUrl
  URL.revokeObjectURL = revokeUrl
  try {
    const drafts = draftProblemFiles()
    const used = new File([new Uint8Array([1, 2])], 'used.png', { type: 'image/png' })
    const removed = new File([new Uint8Array([3, 4])], 'removed.png', { type: 'image/png' })
    const usedKey = drafts.add(used)
    drafts.add(removed)
    expect(drafts.url(usedKey)).toBe('blob:mock')
    const form = drafts.prepare({
      date: '2026-12-18',
      title: 'Test',
      category: '',
      explanation: '',
      explanationImages: [usedKey],
      pic: '',
      steps: [],
    })
    expect(form.get(usedKey)).toBe(used)
    expect(form.get('problem')).toBeInstanceOf(Blob)
    expect(Array.from(form.keys())).toHaveLength(2)
    drafts.clear()
    expect(revokeUrl).toHaveBeenCalledWith('blob:mock')
  } finally {
    URL.createObjectURL = prevCreate
    URL.revokeObjectURL = prevRevoke
  }
})

it('reviews duplicate conflicts before importing and sends chosen skip/update decisions', async () => {
  const candidate = {
    rowIndex: 3,
    date: '2026-12-18',
    title: 'Error backout EBS',
    category: 'EBS',
    explanation: 'Baru',
    pic: 'IGN',
    steps: ['Step 1', 'Step 2'],
  }
  vi.mocked(parseProblemWorkbook).mockResolvedValue([
    { sheet: '2026', items: [candidate], errors: [], matchedHeaders: true },
  ])
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'problems/import/preview') {
      return {
        readyCount: 0,
        duplicatesInFile: [],
        conflicts: [
          {
            rowIndex: 3,
            existingId: 1,
            date: '2026-12-18',
            title: 'Error backout EBS',
            existingCategory: 'EBS',
            incomingCategory: 'EBS',
            existingPic: 'IGN',
            incomingPic: 'IGN',
            existingStepCount: 1,
            incomingStepCount: 2,
            existingHasImages: true,
            existingExplanation: 'Lama',
            incomingExplanation: 'Baru',
          },
        ],
      }
    }
    return { inserted: 0, updated: 1, skipped: 0 }
  })

  const view = mount(ProblemImportModal)
  const input = view.get('input[type=file]')
  Object.defineProperty(input.element, 'files', { value: [new File(['x'], 'problems.xlsx')] })
  await input.trigger('change')
  await flushPromises()
  expect(view.text()).toContain('Data lama punya lampiran gambar')
  await view.findAll('.decision-toggle button')[1].trigger('click')
  await view.get('.dms-actions .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('problems/import', 'POST', {
    items: [candidate],
    decisions: [{ rowIndex: 3, action: 'update' }],
  })
  expect(view.emitted('imported')).toHaveLength(1)
  view.unmount()
})

it('paginates client-side with default 10 rows, selectable page size, and resets page on filter change', async () => {
  const many: ProblemItem[] = Array.from({ length: 25 }, (_, i) => ({
    id: i + 1,
    date: '2026-12-18',
    title: i === 24 ? 'Needle error' : `Problem ${i + 1}`,
    category: 'EBS',
    explanation: '',
    explanationImages: [],
    pic: 'IGN',
    steps: [],
    createdBy: 'admin',
    updatedAt: '2026-12-18T10:00:00Z',
  }))
  vi.mocked(api).mockResolvedValue(many)
  const view = mount(Problems)
  await flushPromises()

  expect(view.findAll('.problems-table tbody tr')).toHaveLength(10)
  expect(view.get('.page-summary').text()).toBe('Menampilkan 1–10 dari 25')
  expect(view.get('.page-indicator').text()).toBe('1 / 3')

  await view.get('[aria-label="Halaman berikutnya"]').trigger('click')
  expect(view.get('.page-summary').text()).toBe('Menampilkan 11–20 dari 25')
  expect(view.get('.page-indicator').text()).toBe('2 / 3')
  expect(view.get('.problems-table tbody tr').text()).toContain('Problem 11')

  await view.get('[aria-label="Baris per halaman"]').setValue('20')
  expect(view.findAll('.problems-table tbody tr')).toHaveLength(20)
  expect(view.get('.page-indicator').text()).toBe('1 / 2')

  await view.get('[aria-label="Halaman berikutnya"]').trigger('click')
  expect(view.get('.page-indicator').text()).toBe('2 / 2')

  await view.get('input[type=search]').setValue('Needle')
  expect(view.findAll('.problems-table tbody tr')).toHaveLength(1)
  expect(view.get('.page-indicator').text()).toBe('1 / 1')
  expect(view.get('.page-summary').text()).toBe('Menampilkan 1–1 dari 1')
  view.unmount()
})
