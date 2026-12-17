export const tags = {
  libur: 'Holiday', imple: 'Implementation', freeze: 'Freeze', event: 'Event', major: 'Major', wfh: 'WFH',
}
export type Entry = {
  id: number | null
  description: string
  start: string
  end: string
  startTime: string
  endTime: string
  tag: keyof typeof tags
}
export function dateKey(date: Date) {
  return [date.getFullYear(), String(date.getMonth()+1).padStart(2,'0'), String(date.getDate()).padStart(2,'0')].join('-')
}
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
