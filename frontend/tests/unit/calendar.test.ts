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
    if (path === 'calendar/config') return { settings:null, googleEnabled:false }
    if (path === 'public/calendar') return {entries:[...items]}
    return []
  })
  const view = mount(Calendar, { props: { editable: true } })
  await flushPromises()
  await view.get('.date-cell').trigger('click')
  await view.get('dialog .primary').trigger('click')
  await view.get('dialog input').setValue('Demo')
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/event','POST',expect.objectContaining({ description:'Demo' }))
  expect(view.get('.date-cell').text()).toContain('Demo')
  await view.get('.date-cell').trigger('click')
  await view.get('[aria-label="Delete event"]').trigger('click')
  expect(items).toHaveLength(1)
  await view.get('dialog .primary').trigger('click')
  await flushPromises()
  expect(items).toHaveLength(0)
  view.unmount()
})

it('opens the standalone Calendar link above Tools and keeps generated entries read-only', async () => {
  const { default: Wiki } = await import('../../src/modules/wiki/Wiki.vue')
  history.replaceState(null,'','#calendar')
  vi.mocked(api).mockImplementation(async path => {
    if (path === 'calendar/config') return { settings:null, googleEnabled:false }
    if (path === 'public/calendar') return {entries:[{...event,id:null,start:'2000-01-01',end:'2099-01-01',tag:'wfh',description:'WFH 2'}]}
    return []
  })
  const view = mount(Wiki,{props:{username:'Team'}})
  await flushPromises()
  expect(view.get('.utilities > a:first-child').attributes('href')).toBe('#calendar')
  expect(view.find('.utilities details a[href="#calendar"]').exists()).toBe(false)
  await view.get('.date-cell').trigger('click')
  expect(view.get('dialog').text()).toContain('WFH 2')
  expect(view.find('[aria-label="Delete event"]').exists()).toBe(false)
  view.unmount()
  history.replaceState(null,'','/')
})

it('saves all four WFH groups together without inventing dates', async () => {
  vi.mocked(api).mockImplementation(async path => path === 'calendar/config' ? { settings:null, googleEnabled:false } : {entries:[]})
  const view = mount(Calendar, { props: { editable: true } })
  await flushPromises()
  expect(view.text()).not.toContain('Sync holidays')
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
