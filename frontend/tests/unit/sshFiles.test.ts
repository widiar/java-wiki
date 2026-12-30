import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import Files from '../../src/modules/webssh/Files.vue'
import { columns, modifiedTime, resizeColumn, resolvePath, sortEntries, type SftpEntry } from '../../src/modules/webssh/ssh'

const api = vi.hoisted(() => vi.fn())
vi.mock('../../src/modules/wiki/api', async original => ({ ...await original<object>(), api }))

const entry = (name: string, modified: number, dir = false): SftpEntry => ({ name, path: '/home/wi/' + name, dir, size: 1, modified })
const listing = [entry('logs', 5, true), entry('src', 9, true), entry('a.txt', 1), entry('b.txt', 3), entry('c.txt', 2)]
const names = (entries: SftpEntry[]) => entries.map(e => e.name)

let view: ReturnType<typeof open>
function open() {
  return mount(Files, { props: { connection: 'c1', label: 'web', home: '/home/wi' }, attachTo: document.body })
}
const row = (name: string) => view.get(`.row[title="${name}"]`)
const rows = () => view.findAll('.row[title]').map(r => r.attributes('title'))
const menu = () => view.findAll('.context-menu button').map(b => b.text())
const menuItem = (label: string) => view.findAll('.context-menu button').find(b => b.text() === label)!

beforeEach(async () => {
  api.mockReset().mockResolvedValue(listing)
  view = open()
  await flushPromises()
})
afterEach(() => view.unmount())

it('resolves typed directories', () => {
  const at = (input: string) => resolvePath(input, '/var/www', '/home/wi')
  expect(at('/etc//nginx/')).toBe('/etc/nginx')
  expect(at('~')).toBe('/home/wi')
  expect(at('~/logs')).toBe('/home/wi/logs')
  expect(at('../log')).toBe('/var/log')
  expect(at('app')).toBe('/var/www/app')
  expect(at('~app')).toBe('/var/www/~app')
  expect(at('/../..')).toBe('/')
  expect(at('')).toBe('/var/www')
})

it('formats modified time at a fixed width', () => {
  expect(modifiedTime(new Date(2026, 0, 5, 9, 7).getTime())).toBe('2026-01-05 09:07')
  expect(modifiedTime(0)).toBe('–')
})

it('sorts folders first in both directions', () => {
  expect(names(sortEntries(listing, 'name', true))).toEqual(['src', 'logs', 'c.txt', 'b.txt', 'a.txt'])
  expect(names(sortEntries(listing, 'modified', true))).toEqual(['src', 'logs', 'b.txt', 'c.txt', 'a.txt'])
  expect(names(sortEntries(listing, 'modified', false))).toEqual(['logs', 'src', 'a.txt', 'c.txt', 'b.txt'])
})

it('sorts by size, largest first, leaving folders in name order', async () => {
  const sized = listing.map((e, i) => ({ ...e, size: [1, 4096, 20, 300, 5][i] }))
  expect(names(sortEntries(sized, 'size', true))).toEqual(['logs', 'src', 'b.txt', 'a.txt', 'c.txt'])
  expect(names(sortEntries(sized, 'size', false))).toEqual(['logs', 'src', 'c.txt', 'a.txt', 'b.txt'])
})

it('resizes columns within limits and remembers the width', async () => {
  const handle = view.get('[aria-label="Size column width"]')
  await handle.trigger('keydown', { key: 'ArrowRight' })
  expect(view.get('.ssh-files').attributes('style')).toContain('--size-width: 58px')
  expect(localStorage.getItem('dms-ssh-size-width')).toBe('58')
  resizeColumn('size', 1)
  expect(columns.size).toBe(40)
})

it('sorts by modified time, newest first, then flips', async () => {
  const button = view.findAll('.columns button')[2]
  await button.trigger('click')
  expect(rows()).toEqual(['src', 'logs', 'b.txt', 'c.txt', 'a.txt'])
  await button.trigger('click')
  expect(rows()).toEqual(['logs', 'src', 'a.txt', 'c.txt', 'b.txt'])
})

it('jumps to a typed directory and keeps the text when it fails', async () => {
  const path = view.get<HTMLInputElement>('.path')
  await path.setValue('../ops/')
  await path.trigger('keydown', { key: 'Enter' })
  await flushPromises()
  expect(api).toHaveBeenLastCalledWith('ssh/connections/c1/files?path=%2Fhome%2Fops')
  expect(path.element.value).toBe('/home/ops')
  api.mockRejectedValueOnce(new Error('nope'))
  await path.setValue('/missing')
  await path.trigger('keydown', { key: 'Enter' })
  await flushPromises()
  expect(view.find('[role=alert]').exists()).toBe(true)
  expect(path.element.value).toBe('/missing')
  await path.trigger('keydown', { key: 'Escape' })
  expect(path.element.value).toBe('/home/ops')
})

it('typing in the list focuses search; a hidden selection cannot be deleted', async () => {
  const search = view.get<HTMLInputElement>('input[type=search]')
  await row('a.txt').trigger('click')
  await row('a.txt').trigger('keydown', { key: 'b' })
  expect(document.activeElement).toBe(search.element)
  await search.setValue('B.T')
  expect(rows()).toEqual(['b.txt'])
  expect(view.get('button[aria-label=Delete]').attributes('disabled')).toBeDefined()
  await search.trigger('keydown', { key: 'Escape' })
  expect(rows()).toHaveLength(5)
  expect(document.activeElement).toBe(view.get('.list').element)
})

it('offers entry actions on a row and folder actions on empty space', async () => {
  await row('logs').trigger('contextmenu')
  expect(menu()).toEqual(['Copy', 'Cut', 'Download', 'Delete'])
  expect(menuItem('Download').attributes('disabled')).toBeDefined()
  await row('a.txt').trigger('contextmenu')
  await menuItem('Copy').trigger('click')
  expect(view.find('.context-menu').exists()).toBe(false)

  await view.get('.list').trigger('contextmenu')
  expect(menu()).toEqual(['Paste', 'Upload', 'New folder'])
  await menuItem('Paste').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('ssh/connections/c1/copy', 'POST', { from: '/home/wi/a.txt', to: '/home/wi/a copy.txt' })
})

it('confirms before deleting from the menu', async () => {
  await row('b.txt').trigger('contextmenu')
  await menuItem('Delete').trigger('click')
  expect(view.get('dialog').text()).toContain('/home/wi/b.txt')
  expect(api).toHaveBeenCalledTimes(1)
})
