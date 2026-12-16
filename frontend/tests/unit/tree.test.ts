import { expect, it } from 'vitest'
import { branch, destinations } from '../../src/modules/wiki/tree'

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
