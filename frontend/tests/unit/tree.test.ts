import { expect, it } from 'vitest'
import { branch } from '../../src/modules/wiki/tree'

const pages = [
  { id: 1, parent: null, space: 1, title: 'Root' },
  { id: 2, parent: 1, space: 1, title: 'Anak' },
  { id: 3, parent: 2, space: 1, title: 'Cucu' },
]

it('mengurutkan jalur dari induk sampai halaman aktif', () => {
  expect(branch(pages, 3).map(p => p.title)).toEqual(['Root', 'Anak', 'Cucu'])
  expect(branch(pages, 4)).toEqual([])
})
