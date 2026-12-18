import { describe, expect, it, vi } from 'vitest'
import { branch, canonicalHash, destinations, pageDrop, pageFromHash, pageHref } from '../../src/modules/wiki/tree'

const pages = [
  { id: 1, parent: null, space: 1, title: 'Root' },
  { id: 2, parent: 1, space: 1, title: 'Anak' },
  { id: 3, parent: 2, space: 1, title: 'Cucu' },
]

it('mengurutkan jalur dari induk sampai halaman aktif', () => {
  expect(branch(pages, 3).map(p => p.title)).toEqual(['Root', 'Anak', 'Cucu'])
  expect(branch(pages, 4)).toEqual([])
})

it('menolak diri sendiri dan keturunan sebagai tujuan pindah', () => {
  expect(destinations(pages, 1)).toEqual([])
  expect(destinations(pages, 2).map(p => p.id)).toEqual([1])
})

import { RequestError } from '../../src/modules/wiki/api'
it('gives a readable error for a missing page or expired session', () => {
  expect(new RequestError(404).message).toContain('not found')
  expect(new RequestError(401).message).toContain('Sign in')
})

describe('slug URLs', () => {
  const items = [{ id: 4, parent: null, space: 1, title: 'Getting Started', slug: 'getting-started', spaceSlug: 'eng' }]

  it('resolves canonical, renamed and legacy hashes to page ids', async () => {
    const resolve = vi.fn().mockResolvedValue(4)
    expect(pageHref(items[0]!)).toBe('#/eng/getting-started')
    expect(await pageFromHash('#/eng/getting-started', items, resolve)).toBe(4)
    expect(resolve).not.toHaveBeenCalled()
    expect(await pageFromHash('#/eng/old-title', items, resolve)).toBe(4)
    expect(resolve).toHaveBeenCalledWith('space=eng&slug=old-title')
    expect(await pageFromHash('#page-4', items, resolve)).toBe(4)
    expect(await pageFromHash('#trash', items, resolve)).toBeUndefined()
    expect(await pageFromHash('', items, resolve)).toBe(0)
  })

  it('replaces a legacy or old URL with the canonical slug without adding history', () => {
    history.replaceState(null, '', '#page-4')
    const length = history.length
    expect(canonicalHash(items, 4)).toBe('#/eng/getting-started')
    expect(location.hash).toBe('#/eng/getting-started')
    expect(history.length).toBe(length)
    history.replaceState(null, '', '/')
  })
})

it('places pages above, below or inside a target without creating a cycle', () => {
  const other = { id: 4, space: 2, parent: null, title: 'Docs' }
  const items = [...pages, other, { ...other, id: 5 }]
  expect(pageDrop(items, 1, other, 'above')?.before).toBe(4)
  expect(pageDrop(items, 1, other, 'below')?.before).toBe(5)
  expect(pageDrop(items, 1, other, 'inside')?.parent).toBe(4)
  expect(pageDrop(items, 1, pages[2], 'inside')).toBeUndefined()
})
