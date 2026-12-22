import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Calendar from '../../src/modules/calendar/Calendar.vue'
import { dateKey, monthDays, type Entry } from '../../src/modules/calendar/calendar'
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
  expect(view.find('.work-list').exists()).toBe(true)
  expect(view.findAll('dialog input[type=time]')).toHaveLength(2)
  const times = view.findAll<HTMLInputElement>('.work-card input[type=time]')
  await times[0].setValue('09:00')
  await times[1].setValue('10:30')
  view.getComponent({ name: 'WorkDescriptionEditor' }).vm.$emit('update:modelValue', '- Cek log')
  await flushPromises()
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/event','POST',expect.objectContaining({
    description:'Demo',
    tag:'support',
    startTime:'',
    endTime:'',
    workDetails:[{ startTime:'09:00', endTime:'10:30', description:'- Cek log' }],
  }))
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
  expect(guest.findAll('.event-filters [aria-pressed]')).toHaveLength(8)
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

it('renders icon-only piket button left of WFH badges, opens modal with full names for guests, and supports filter toggle', async () => {
  const piket = [{ start: '2000-01-01', end: '2099-01-01', weekNo: 51, pic1: 'IGN', pic2: 'IVE', pic3: 'RDY' }]
  const picNames = { IGN: 'Ignatius Pratama', IVE: 'Iverson Santoso' }
  vi.mocked(api).mockClear().mockImplementation(async () => ({
    entries: [{ ...event, id: null, start: '2000-01-01', end: '2099-01-01', tag: 'wfh', description: 'WFH 1' }],
    piket,
    picNames,
    holidayStatus: 'ready',
  }))
  const guest = mount(Calendar)
  await flushPromises()
  expect(guest.text()).not.toContain('Piket Minggu Ini')
  expect(guest.find('[aria-label="Piket schedule"]').exists()).toBe(false)
  const badges = guest.get('.groups').findAll('button')
  expect(badges[0].classes()).toContain('piket-badge')
  expect(badges[0].text()).toBe('')
  expect(badges[1].classes()).toContain('day-badge')
  expect(badges[1].text()).toBe('A')
  await badges[0].trigger('click')
  const modal = guest.get('.piket-detail-dialog')
  expect(modal.text()).toContain('Minggu 51')
  expect(modal.text()).toContain('IGN')
  expect(modal.text()).toContain('Ignatius Pratama')
  expect(modal.text()).toContain('IVE')
  expect(modal.text()).toContain('Iverson Santoso')
  expect(modal.text()).toContain('RDY')
  expect(modal.text()).toContain('Nama belum diatur')
  await guest.get('[title="Hide Piket"]').trigger('click')
  expect(guest.find('.piket-badge').exists()).toBe(false)
  await guest.get('[title="Show Piket"]').trigger('click')
  expect(guest.find('.piket-badge').exists()).toBe(true)
  guest.unmount()
  localStorage.removeItem('dms-calendar-hidden:guest')
})

it('parses piket sheets across years and computes partial upsert diff', async () => {
  const { parsePiketSheet, diffPiket } = await import('../../src/modules/calendar/piketExcel')
  const sheet2026 = parsePiketSheet('2026', [
    ['No', 'Start Date', 'End Date', 'PIC 1', 'PIC 2', 'PIC 3'],
    [51, '2026/12/21', '2026/12/27', 'ign', 'ive', 'rdy'],
    [52, '2026/12/28', '2027/1/3', 'MAW', 'IGN', 'RDY'],
  ])
  expect(sheet2026.errors).toEqual([])
  expect(sheet2026.entries).toEqual([
    { start: '2026-12-21', end: '2026-12-27', weekNo: 51, pic1: 'IGN', pic2: 'IVE', pic3: 'RDY' },
    { start: '2026-12-28', end: '2027-01-03', weekNo: 52, pic1: 'MAW', pic2: 'IGN', pic3: 'RDY' },
  ])
  const diff = diffPiket(sheet2026.entries, [
    { start: '2026-12-14', end: '2026-12-20', weekNo: 50, pic1: 'FFZ', pic2: 'GRS', pic3: 'RDY' },
    { start: '2026-12-21', end: '2026-12-27', weekNo: 51, pic1: 'GRS', pic2: 'IVE', pic3: 'RDY' },
  ])
  expect(diff).toEqual({ inserted: 1, updated: 1, unchanged: 0, duplicates: [] })
})

it('skips title rows above the header and trailing legend rows while still reporting table errors', async () => {
  const { parsePiketSheet } = await import('../../src/modules/calendar/piketExcel')
  const clean = parsePiketSheet('2026', [
    ['Jadwal Piket Tim DIMAS 2026', null, null, null, null, null],
    ['No', 'Start Date', 'End Date', 'PIC 1', 'PIC 2', 'PIC 3'],
    [1, '05/01/2026', '11/01/2026', 'IGN', 'MAW', 'RDY'],
    [52, '28/12/2026', '03/01/2027', 'MAW', 'IGN', 'RDY'],
    [null, null, null, null, null, null],
    [null, 'Legend', null, null, null, null],
    [null, 'Piket minggu ini', null, null, null, null],
  ])
  expect(clean.errors).toEqual([])
  expect(clean.entries).toEqual([
    { start: '2026-01-05', end: '2026-01-11', weekNo: 1, pic1: 'IGN', pic2: 'MAW', pic3: 'RDY' },
    { start: '2026-12-28', end: '2027-01-03', weekNo: 52, pic1: 'MAW', pic2: 'IGN', pic3: 'RDY' },
  ])

  const withTypo = parsePiketSheet('2026', [
    ['Jadwal Piket Tim DIMAS 2026', null, null, null, null, null],
    ['No', 'Start Date', 'End Date', 'PIC 1', 'PIC 2', 'PIC 3'],
    [1, '05/01/2026', '11/01/2026', 'IGN', 'MAW', 'RDY'],
    [2, '31/02/2026', '18/01/2026', 'IVE', 'IGN', 'RDY'],
    [null, 'Legend', null, null, null, null],
    [null, 'Piket minggu ini', null, null, null, null],
  ])
  expect(withTypo.entries).toHaveLength(1)
  expect(withTypo.errors).toEqual(['Baris 4: tanggal mulai/selesai tidak valid.'])
})

it('round-trips bullet lists, numbered lists, and paragraphs for work descriptions', async () => {
  const { parseDescriptionBlocks, parseDescriptionToDoc, serializeDocToDescription } =
    await import('../../src/modules/calendar/workDescription')
  const raw = 'Ringkasan\n- Cek DB\n- Restart service\n1. Smoke test\n2. Kabari user'
  expect(parseDescriptionBlocks(raw)).toEqual([
    { type: 'p', text: 'Ringkasan' },
    { type: 'ul', items: ['Cek DB', 'Restart service'] },
    { type: 'ol', start: 1, items: ['Smoke test', 'Kabari user'] },
  ])
  expect(serializeDocToDescription(parseDescriptionToDoc(raw))).toBe(raw)
  expect(serializeDocToDescription(parseDescriptionToDoc(''))).toBe('')
})

it('switches EventForm between time fields and required multi-item work details with list toolbar', async () => {
  const { default: EventForm } = await import('../../src/modules/calendar/EventForm.vue')
  const view = mount(EventForm, {
    props: {
      initial: { id: null, description: 'Release', start: '2026-12-22', end: '2026-12-22', startTime: '', endTime: '', tag: 'event', workDetails: [] },
      busy: false,
      error: '',
    },
  })
  expect(view.find('.work-list').exists()).toBe(false)
  await view.get('[role=combobox] span').trigger('click')
  await view.findAll('[role=option]').find(o => o.text() === 'Implementation')!.trigger('click')
  expect(view.find('.work-list').exists()).toBe(true)
  expect(view.find('label:has(input[type=time])').text()).toContain('Perkiraan start')
  expect(view.find('[aria-label="Bullet list"]').exists()).toBe(true)
  expect(view.find('[aria-label="Numbered list"]').exists()).toBe(true)
  await view.get('.add-work').trigger('click')
  expect(view.findAll('.work-card')).toHaveLength(2)
  view.unmount()
})

it('expands day modal to XL only when more than 4 events and collapses >2 work details behind Lihat detail', async () => {
  const base = { start: '2000-01-01', end: '2099-01-01', startTime: '', endTime: '' }
  const fourEvents: Entry[] = Array.from({ length: 4 }, (_, i) => ({
    ...base,
    id: i + 1,
    tag: 'event',
    description: `Event ${i + 1}`,
  }))
  vi.mocked(api).mockClear().mockResolvedValue({ entries: fourEvents })
  const view4 = mount(Calendar)
  await flushPromises()
  await view4.get('.date-cell').trigger('click')
  expect(view4.get('dialog').classes()).not.toContain('calendar-dialog-xl')
  view4.unmount()

  const fiveEvents: Entry[] = [
    ...fourEvents,
    {
      ...base,
      id: 5,
      tag: 'imple',
      description: 'Big Deploy',
      workDetails: [
        { startTime: '01:00', endTime: '02:00', description: '- Backup DB' },
        { startTime: '02:00', endTime: '03:00', description: '1. Migrate schema' },
        { startTime: '03:00', endTime: '04:00', description: 'Deploy app' },
      ],
    },
    {
      ...base,
      id: 6,
      tag: 'support',
      description: 'Small Support',
      workDetails: [
        { startTime: '08:00', endTime: '09:00', description: '- Cek alert' },
        { startTime: '09:00', endTime: '10:00', description: 'Restart job' },
      ],
    },
  ]
  vi.mocked(api).mockClear().mockResolvedValue({ entries: fiveEvents })
  const view = mount(Calendar)
  await flushPromises()
  await view.get('.date-cell').trigger('click')
  expect(view.get('dialog').classes()).toContain('calendar-dialog-xl')
  const items = view.findAll('dialog .cal-item')
  const bigDeploy = items.find(i => i.text().includes('Big Deploy'))!
  expect(bigDeploy.find('.work-preview-list').exists()).toBe(false)
  expect(bigDeploy.find('.work-detail-btn').text()).toBe('Lihat detail')
  const smallSupport = items.find(i => i.text().includes('Small Support'))!
  expect(smallSupport.find('.work-preview-list').exists()).toBe(true)
  expect(smallSupport.find('.work-preview-list ul li').text()).toBe('Cek alert')
  expect(smallSupport.find('.work-detail-btn').exists()).toBe(false)

  await bigDeploy.get('.work-detail-btn').trigger('click')
  const detailModal = view.get('.work-detail-dialog')
  expect(detailModal.text()).toContain('Big Deploy')
  expect(detailModal.findAll('.work-detail-card')).toHaveLength(3)
  expect(detailModal.find('ul li').text()).toBe('Backup DB')
  expect(detailModal.find('.work-desc-view ol li').text()).toBe('Migrate schema')
  await detailModal.findAll('button').find(b => b.text() === 'Kembali')!.trigger('click')
  expect(view.get('dialog').classes()).toContain('calendar-dialog-xl')
  view.unmount()
})

it('lets admins reschedule work events, to a new date or TBD, and marks the status on the bar', async () => {
  const key = dateKey(new Date())
  const work: Entry = {
    id: 9, tag: 'imple', description: 'Deploy', start: key, end: key, startTime: '', endTime: '',
    workDetails: [{ startTime: '01:00', endTime: '02:00', description: 'Deploy' }],
  }
  let items: Entry[] = [work, { ...work, id: 10, tag: 'event', description: 'Meeting', workDetails: [] }]
  vi.mocked(api).mockReset().mockImplementation(async path =>
    path === 'calendar/config' ? { settings: null, holidayYears: [] } : { entries: items })
  const view = mount(Calendar, { props: { editable: true } })
  await flushPromises()
  const openStatus = async () => {
    await view.get(`[data-date="${key}"] .date-cell`).trigger('click')
    expect(view.findAll('[aria-label="Ubah status"]')).toHaveLength(1)
    await view.get('[aria-label="Ubah status"]').trigger('click')
  }
  await openStatus()
  await view.get('[role=combobox] span').trigger('click')
  await view.findAll('[role=option]').find(o => o.text() === 'Resched')!.trigger('click')
  expect(view.get('dialog .primary').attributes('disabled')).toBeDefined()
  await view.get('dialog input[type=checkbox]').setValue(true)
  await view.get('dialog textarea').setValue(' Nunggu vendor ')
  items = [{ ...work, status: 'tbd', statusNote: 'Nunggu vendor' }, items[1]]
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/event/9/status', 'PUT', { status: 'tbd', note: 'Nunggu vendor', start: key, end: key })
  expect(view.find('.strip[data-status=tbd]').exists()).toBe(true)

  await openStatus()
  await view.get('dialog input[type=checkbox]').setValue(false)
  const dates = view.findAll('dialog input[type=date]')
  await dates[1].setValue('2099-01-02')
  await dates[0].setValue('2099-01-02')
  items = [{ ...work, start: '2099-01-02', end: '2099-01-02', status: 'resched', statusNote: 'Nunggu vendor', rescheduledFrom: key }]
  await view.get('dialog form').trigger('submit')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('calendar/event/9/status', 'PUT', { status: 'resched', note: 'Nunggu vendor', start: '2099-01-02', end: '2099-01-02' })
  expect(view.get('.strip[data-status=resched]').text()).toBe('↻ Deploy')
  await view.get('[data-date="2099-01-02"] .date-cell').trigger('click')
  expect(view.get('.event-status').text()).toContain('dari ' + key)
  view.unmount()
})
