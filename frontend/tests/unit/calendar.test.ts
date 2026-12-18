import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Calendar from '../../src/modules/calendar/Calendar.vue'
import { monthDays, type Entry } from '../../src/modules/calendar/calendar'
import { api } from '../../src/modules/wiki/api'
vi.mock('../../src/modules/wiki/api', () => ({ api: vi.fn(), message: String }))

const event: Entry = { id: 3, tag: 'freeze', start:'2028-01-24', end:'2028-02-02', startTime:'', endTime:'', description:'Freeze' }

it('includes both ends of an event crossing months and handles leap days', () => {
  const feb = monthDays(new Date(2028,1,1), [event])
  expect(feb).toHaveLength(29)
  expect(feb.filter(d => d.events.length).map(d => d.day)).toEqual([1,2])
  expect(monthDays(new Date(2028,0,1),[event])[23].events).toEqual([event])
})

it('opens a day, creates an event, and confirms before deleting it', async () => {
  const items: Entry[] = []
  vi.mocked(api).mockImplementation(async (path,method,data) => {
    if (method === 'POST') items.push({ ...data as Entry, id: 4 })
    if (method === 'DELETE') items.pop()
    if (path === 'calendar/config') return { settings:null, holidayYears:[] }
    if (path === 'public/calendar') return {entries:[...items]}
    return []
  })
  const view = mount(Calendar, { props: { editable: true } })
  await flushPromises()
  await view.get('.date-cell').trigger('click')
  await view.get('dialog .primary').trigger('click')
  await view.get('dialog input').setValue('Demo')
  const type = view.get('[role=combobox]')
  await type.get('span').trigger('click')
  expect(type.attributes('aria-expanded')).toBe('true')
  await view.findAll('[role=option]').find(option => option.text() === 'Support')!.trigger('click')
  expect(type.attributes('aria-expanded')).toBe('false')
  expect(type.text()).toBe('Support')
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/event','POST',expect.objectContaining({ description:'Demo', tag:'support' }))
  expect(view.get('.date-cell .strip[data-tag=support]').text()).toContain('Demo')
  await view.get('.date-cell').trigger('click')
  await view.get('[aria-label="Delete event"]').trigger('click')
  expect(items).toHaveLength(1)
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  expect(items).toHaveLength(0)
  view.unmount()
})

it('opens the standalone Calendar link above Tools and ignores a date with WFH alone', async () => {
  const { default: Wiki } = await import('../../src/modules/wiki/Wiki.vue')
  history.replaceState(null,'','#calendar')
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'calendar/config') return { settings:null, holidayYears:[] }
    if (path === 'public/calendar') return {entries:[{...event,id:null,start:'2000-01-01',end:'2099-01-01',tag:'wfh',description:'WFH 2'}]}
    return []
  })
  const view = mount(Wiki,{props:{username:'Team'}})
  await flushPromises()
  expect(view.get('.utilities > a:first-child').attributes('href')).toBe('#calendar')
  expect(view.find('.utilities details a[href="#calendar"]').exists()).toBe(false)
  await view.get('.date-cell').trigger('click')
  expect(view.find('dialog').exists()).toBe(false)
  expect(view.find('[aria-label="Delete event"]').exists()).toBe(false)
  view.unmount()
  history.replaceState(null,'','/')
})

it('saves all four WFH groups together without inventing dates', async () => {
  vi.mocked(api).mockImplementation(async path => path === 'calendar/config' ? { settings:null, holidayYears:[] } : {entries:[]})
  const view = mount(Calendar, { props: { editable: true } })
  await flushPromises()
  expect(view.text()).not.toContain('Sync holidays')
  expect(view.text()).not.toContain('Set up WFH rotation')
  await view.get('[aria-label="Calendar settings"]').trigger('click')
  const fields = view.findAll<HTMLInputElement>('input[type=date]')
  const anchors = ['2026-12-07','2026-12-08','2026-12-09','2026-12-10']
  const dates = ['2026-12-01','2026-12-31',...anchors]
  expect(fields).toHaveLength(6)
  for (const [i,field] of fields.entries()) {
    expect(field.element.value).toBe('')
    await field.setValue(dates[i])
  }
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/config','POST',expect.objectContaining({ anchors, start:dates[0], end:dates[1] }))
  view.unmount()
})

it('lets guests open Calendar and read event details without requesting settings or exposing edits', async () => {
  const { default: GuestReader } = await import('../../src/modules/wiki/GuestReader.vue')
  history.replaceState(null,'','#calendar')
  vi.mocked(api).mockClear().mockImplementation(async path => path === 'public/calendar'
    ? {entries:[{...event,start:'2000-01-01',end:'2099-01-01'}],holidayStatus:'unavailable'} : [])
  const view = mount(GuestReader)
  await flushPromises()
  expect(view.get('.utilities a').attributes('aria-current')).toBe('page')
  expect(view.text()).toContain('WFH dates are unavailable')
  await view.get('.date-cell').trigger('click')
  expect(view.get('dialog').text()).toContain('Freeze')
  expect(view.find('[aria-label="Calendar settings"],[aria-label="Delete event"],[aria-label="Edit event"],.calendar .primary').exists()).toBe(false)
  expect(vi.mocked(api).mock.calls.map(call => call[0]).sort()).toEqual(['public/calendar','public/pages'])
  view.unmount()
  history.replaceState(null,'','/')
})

it('separates WFH badges from continuous freeze and holiday bars', async () => {
  const { default: MonthGrid } = await import('../../src/modules/calendar/MonthGrid.vue')
  const entries: Entry[] = [
    event,
    {...event,tag:'libur',start:'2028-01-25',end:'2028-01-25',description:'Holiday'},
    ...[1,2,3,4].map((n): Entry => ({...event,tag:'wfh',start:'2028-01-2'+n,end:'2028-01-2'+n,description:'WFH '+n})),
  ]
  const view = mount(MonthGrid,{props:{month:new Date(2028,0,1),entries}})
  const cells = view.findAll('.date-cell')
  expect(view.findAll('.day-badge').map(b => b.text())).toEqual(['A','B','C','D'])
  expect(cells[22].attributes('disabled')).toBeUndefined()
  expect(cells[23].attributes('disabled')).toBeUndefined()
  await cells[23].trigger('click')
  expect(view.emitted('select')).toEqual([['2028-01-24']])
  expect(cells[23].get('.strip.first').text()).toBe('Freeze')
  expect(cells[24].get('.strip:not(.upper)').text()).toBe('')
  expect(cells[24].get('.strip.upper').text()).toBe('Holiday')
  expect(cells[29].get('.strip').text()).toBe('Freeze')
  await view.setProps({month:new Date(2028,1,1)})
  expect(view.get('.strip').classes()).not.toContain('first')
  expect(view.findAll('.date-cell')[1].get('.strip.last').text()).toBe('')
  view.unmount()
})

it.each([[2,12],[12,2]])('opens an unsaved event for drag from %i to %i', async (from,to) => {
  vi.mocked(api).mockClear().mockImplementation(async path => path === 'calendar/config' ? {settings:null} : {entries:[]})
  const view = mount(Calendar,{props:{editable:true}})
  await flushPromises()
  const cells = view.findAll('.date-cell')
  vi.spyOn(view.get(".month-grid").element, "setPointerCapture").mockImplementation(() => {})
  const previous = document.elementFromPoint
  document.elementFromPoint = () => cells[to-1].element
  try {
    await cells[from-1].trigger('pointerdown',{button:0,pointerId:1})
    await view.get(".month-grid").trigger('pointermove',{pointerId:1})
    expect(view.findAll('.marked')).toHaveLength(11)
    await view.get(".month-grid").trigger('pointerup',{pointerId:1})
    expect(view.findAll<HTMLInputElement>('dialog input[type=date]').map(f => f.element.value.slice(-2))).toEqual(['02','12'])
    expect(vi.mocked(api).mock.calls.some(call => call[1] === 'POST')).toBe(false)
  } finally {
    document.elementFromPoint = previous
    view.unmount()
  }
})

it('opens the public WFH roster separately and allows members to save all four groups', async () => {
  const groups = {a:['One'],b:[],c:[],d:[]}
  vi.mocked(api).mockImplementation(async path => path === 'calendar/config' ? {settings:null} : {
    groups, entries:[{...event,id:null,start:'2000-01-01',end:'2099-01-01',tag:'wfh',description:'WFH 1'}],
  })
  const guest = mount(Calendar)
  await flushPromises()
  await guest.get('.day-badge').trigger('click')
  expect(guest.get('dialog li').text()).toBe('One')
  expect(guest.find('[aria-label="WFH groups"]').exists()).toBe(false)
  guest.unmount()
  const view = mount(Calendar,{props:{editable:true}})
  await flushPromises()
  await view.get('[aria-label="WFH groups"]').trigger('click')
  await view.get('textarea').setValue(' One \n Two \n')
  await view.get('form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/groups','POST',{...groups,a:['One','Two']})
  view.unmount()
})

it('turns the month at the edge and retains the start of the drag', async () => {
  const { default: MonthGrid } = await import('../../src/modules/calendar/MonthGrid.vue')
  const view = mount(MonthGrid,{props:{editable:true,month:new Date(2028,11,1),entries:[]}})
  const grid = view.get('.month-grid')
  vi.spyOn(grid.element,'setPointerCapture').mockImplementation(() => {})
  vi.spyOn(grid.element,'getBoundingClientRect').mockReturnValue(new DOMRect(0,0,700,500))
  const previous = document.elementFromPoint
  document.elementFromPoint = () => null
  vi.useFakeTimers()
  try {
    await view.get('.date-cell').trigger('pointerdown',{pointerId:1,button:0})
    await grid.trigger('pointermove',{pointerId:1,clientX:699,clientY:250})
    await vi.advanceTimersByTimeAsync(650)
    expect(view.emitted('turn')).toEqual([[1]])
    await view.setProps({month:new Date(2029,0,1)})
    await grid.trigger('pointerup',{pointerId:1})
    expect(view.emitted('range')).toEqual([['2028-12-01','2029-01-01']])
    await vi.advanceTimersByTimeAsync(1200)
    expect(view.emitted('turn')).toHaveLength(1)
  } finally {
    vi.useRealTimers()
    document.elementFromPoint = previous
    view.unmount()
  }
})

it('shows only non-WFH events in a mixed day dialog', async () => {
  const day = {...event,start:'2000-01-01',end:'2099-01-01'}
  vi.mocked(api).mockResolvedValue({entries:[day,{...day,id:null,tag:'wfh',description:'WFH 2'}]})
  const view = mount(Calendar)
  await flushPromises()
  await view.get('.date-cell').trigger('click')
  expect(view.get('dialog').text()).toContain('Freeze')
  expect(view.get('dialog').text()).not.toContain('WFH')
  expect(view.findAll('dialog .cal-item')).toHaveLength(1)
  view.unmount()
})

it('filters the grid and details locally, keeping guest and member choices separate', async () => {
  const day = {...event,start:'2000-01-01',end:'2099-01-01'}
  vi.mocked(api).mockClear().mockImplementation(async path => path === 'calendar/config' ? {settings:null} : {
    entries:[day,{...day,id:5,tag:'support',description:'On call'},{...day,id:null,tag:'wfh',description:'WFH 1'}],
  })
  const guest = mount(Calendar)
  await flushPromises()
  expect(guest.findAll('.event-filters [aria-pressed]')).toHaveLength(7)
  await guest.get('[title="Hide Freeze"]').trigger('click')
  await guest.get('[title="Hide WFH"]').trigger('click')
  expect(guest.find('.day-badge').exists()).toBe(false)
  await guest.get('.date-cell').trigger('click')
  expect(guest.get('dialog').text()).toContain('On call')
  expect(guest.get('dialog').text()).not.toContain('Freeze')
  guest.unmount()
  const member = mount(Calendar,{props:{editable:true,username:'Team'}})
  await flushPromises()
  expect(member.find('.day-badge').exists()).toBe(true)
  await member.get('[title="Hide Support"]').trigger('click')
  expect(member.find('.strip[data-tag=support]').exists()).toBe(false)
  member.unmount()
  const restored = mount(Calendar)
  await flushPromises()
  expect(restored.find('.strip[data-tag=freeze]').exists()).toBe(false)
  expect(restored.find('.strip[data-tag=support]').exists()).toBe(true)
  await restored.get('.event-filters button:last-child').trigger('click')
  expect(restored.find('.day-badge').exists()).toBe(true)
  expect(restored.find('.strip[data-tag=freeze]').exists()).toBe(true)
  expect(vi.mocked(api).mock.calls.every(call => !call[1])).toBe(true)
  restored.unmount()
  localStorage.removeItem('dms-calendar-hidden:guest')
  localStorage.removeItem('dms-calendar-hidden:member:Team')
})

it('previews all visible titles including overflow and separates dates and times in details', async () => {
  const day = {...event,start:'2000-01-01',end:'2099-01-01'}
  vi.mocked(api).mockResolvedValue({entries:[
    {...day,description:'Review',tag:'event',startTime:'09:00',endTime:'10:30'},
    {...day,description:'Freeze'}, {...day,description:'On call',tag:'support'},
    {...day,description:'WFH 2',tag:'wfh'},
  ]})
  const view = mount(Calendar)
  await flushPromises()
  const card = view.get('.day')
  expect(card.get('.more-count').text()).toBe('+1')
  await card.trigger('mouseenter')
  expect(card.findAll('.day-titles li').map(li => li.text())).toEqual(['Review','Freeze','On call'])
  await card.trigger('mouseleave')
  expect(card.find('.day-titles').exists()).toBe(false)
  await card.get('.date-cell').trigger('click')
  expect(view.get('.event-when').text()).toContain('2000-01-01 – 2099-01-01')
  expect(view.get('.event-time').text()).toMatch(/\|\s*09:00 – 10:30/)
  expect(view.findAll('.event-time svg')).toHaveLength(1)
  view.unmount()
})

it('previews a holiday replacement and imports only after confirmation without losing draft settings', async () => {
  vi.mocked(api).mockClear().mockImplementation(async path => path === 'calendar/config'
    ? { settings: null, holidayYears: [2025, 2026] } : { entries: [] })
  const view = mount(Calendar, { props: { editable: true } })
  await flushPromises()
  await view.get('[aria-label="Calendar settings"]').trigger('click')
  await view.get('input[type=date]').setValue('2026-01-02')
  const input = view.get('input[type=file]')
  const data = { version: 1, startYear: 2026, endYear: 2026, holidays: [{ date: '2026-01-01', name: 'Test' }] }
  Object.defineProperty(input.element, 'files', { value: [new File([JSON.stringify(data)], 'test.json')] })
  await input.trigger('change')
  await vi.waitFor(() => expect(view.text()).toContain('Replace holidays for 2026.'))
  expect(api).not.toHaveBeenCalledWith('calendar/holidays', 'POST', data)
  await view.get('.holiday-import button.primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/holidays', 'POST', data)
  expect(view.get<HTMLInputElement>('input[type=date]').element.value).toBe('2026-01-02')
  view.unmount()
})
