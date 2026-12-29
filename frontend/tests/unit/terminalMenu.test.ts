import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, expect, it, vi } from 'vitest'
import TerminalView from '../../src/modules/webssh/Terminal.vue'

const term = vi.hoisted(() => ({ selection: '', paste: vi.fn(), focus: vi.fn() }))
vi.mock('@xterm/xterm', () => ({ Terminal: class {
  cols = 80; rows = 24
  loadAddon() {} open() {} reset() {} write() {} onData() {} onResize() {} dispose() {}
  focus = term.focus
  paste = term.paste
  getSelection() { return term.selection }
} }))
vi.mock('@xterm/addon-fit', () => ({ FitAddon: class { fit() {} } }))
vi.stubGlobal('ResizeObserver', class { observe() {} disconnect() {} })
vi.stubGlobal('WebSocket', class { static OPEN = 1; close() {} })
const clipboard = { writeText: vi.fn(), readText: vi.fn() }
afterEach(() => { vi.resetAllMocks() })

async function open() {
  Object.defineProperty(navigator, 'clipboard', { value: clipboard, configurable: true })
  const view = mount(TerminalView, { props: { target: {} as never, host: 'h', port: 22, active: true }, attachTo: document.body })
  const event = new MouseEvent('contextmenu', { bubbles: true, cancelable: true })
  view.find('.screen').element.dispatchEvent(event)
  await flushPromises()
  expect(event.defaultPrevented).toBe(true)
  const [copy, paste] = view.findAll('.terminal-menu button')
  return { view, copy, paste }
}

it('copies the selection from the right-click menu', async () => {
  term.selection = 'uptime'
  const { view, copy } = await open()
  await copy.trigger('click')
  expect(clipboard.writeText).toHaveBeenCalledWith('uptime')
  expect(view.find('.terminal-menu').exists()).toBe(false)
  view.unmount()
})

it('pastes the clipboard and disables Copy without a selection', async () => {
  term.selection = ''
  clipboard.readText.mockResolvedValue('ls -la')
  const { view, copy, paste } = await open()
  expect(copy.attributes('disabled')).toBeDefined()
  await paste.trigger('click')
  await flushPromises()
  expect(term.paste).toHaveBeenCalledWith('ls -la')
  view.unmount()
})

it('points to Shift+Insert when the browser blocks clipboard reading', async () => {
  const { view, paste } = await open()
  Object.defineProperty(navigator, 'clipboard', { value: undefined, configurable: true })
  await paste.trigger('click')
  await flushPromises()
  expect(term.paste).not.toHaveBeenCalled()
  expect(view.get('.notice').text()).toContain('Shift+Insert')
  view.unmount()
})
