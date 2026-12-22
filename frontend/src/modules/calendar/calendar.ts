export const tags = {
  libur: 'Holiday', imple: 'Implementation', freeze: 'Freeze', event: 'Event', support: 'Support', major: 'Major', wfh: 'WFH',
}
export const filterTags = { ...tags, piket: 'Piket' } as const
export type FilterTag = keyof typeof filterTags
export type PiketEntry = {
  start: string
  end: string
  weekNo: number | null
  pic1: string
  pic2: string
  pic3: string
}
export type PicNames = Record<string, string>
export type PiketImportResult = { inserted: number; updated: number; unchanged: number }
export function piketForDate(entries: PiketEntry[], key: string): PiketEntry | undefined {
  return entries.find(p => p.start <= key && p.end >= key)
}
export type WorkDetail = {
  startTime: string
  endTime: string
  description: string
}
export type Entry = {
  id: number | null
  description: string
  start: string
  end: string
  startTime: string
  endTime: string
  tag: keyof typeof tags
  workDetails?: WorkDetail[]
  status?: EventStatus
  statusNote?: string
  rescheduledFrom?: string | null
}
/** '' is a normal scheduled event; 'tbd' is rescheduled without a new date yet. */
export type EventStatus = '' | 'done' | 'canceled' | 'resched' | 'tbd'
export type StatusChange = { status: EventStatus; note: string; start: string; end: string }
export const statusLabels: Record<EventStatus, string> = {
  '': 'Scheduled', done: 'Done', canceled: 'Canceled', resched: 'Resched', tbd: 'Resched: TBD',
}
export function usesWorkDetails(tag: Entry['tag']) {
  return tag === 'support' || tag === 'imple'
}
export function dateKey(date: Date) {
  return [date.getFullYear(), String(date.getMonth()+1).padStart(2,'0'), String(date.getDate()).padStart(2,'0')].join('-')
}
/** Every day of `month` with the entries that cover it (dates compared as YYYY-MM-DD strings). */
export function monthDays(month: Date, entries: Entry[]) {
  const y = month.getFullYear(), m = month.getMonth()
  return Array.from({ length: new Date(y,m+1,0).getDate() }, (_,i) => {
    const date = new Date(y,m,i+1)
    const key = dateKey(date)
    const events = entries.filter(e => e.start <= key && e.end >= key)
    return { key, day: i+1, weekend: [0,6].includes(date.getDay()), events }
  })
}

export type Settings = {
  start: string
  end: string
  anchors: string[]
  countHolidays: boolean
  exclude: string[]
}

/** "WFH 1".."WFH 4" -> "A".."D". */
export function groupLetter(entry: Entry) {
  return 'ABCD'[Number(entry.description.slice(-1)) - 1]
}

/**
 * Month grid data. WFH entries become group letters; other events are laid out in lanes so a
 * multi-day event keeps the same row on every day it spans. Only the first two lanes are drawn
 * as bars; `more` counts the remaining events.
 */
export function calendarDays(month: Date, entries: Entry[]) {
  // Assign a continuous bar to the same lane until its last day.
  const lanes: (Entry | undefined)[] = []
  return monthDays(month, entries).map(day => {
    const groups = day.events.filter(e => e.tag === 'wfh').map(groupLetter)
    const events = day.events.filter(e => e.tag !== 'wfh')
      .sort((a,b) => a.start.localeCompare(b.start) || b.end.localeCompare(a.end))
    for (const [i,e] of lanes.entries()) {
      if (e && e.end < day.key) lanes[i] = undefined
    }
    for (const e of events) {
      if (lanes.includes(e)) continue
      const free = lanes.indexOf(undefined)
      lanes[free < 0 ? lanes.length : free] = e
    }
    return { ...day, groups, titles: events.map(e => e.description), bars: lanes.slice(0,2), more: lanes.slice(2).filter(Boolean).length }
  })
}

export const groupKeys = ['a','b','c','d'] as const
export type GroupKey = typeof groupKeys[number]
export type Groups = Record<GroupKey,string[]>
