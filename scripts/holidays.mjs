import { writeFile } from 'node:fs/promises'
import { pathToFileURL } from 'node:url'

const calendar = 'id.indonesian#holiday@group.v.calendar.google.com'
const endpoint = 'https://www.googleapis.com/calendar/v3/calendars/' + encodeURIComponent(calendar) + '/events'

export async function download(startYear, endYear, key, request = fetch) {
  if (![startYear, endYear].every(y => Number.isInteger(y) && y >= 1000 && y <= 9998) || startYear > endYear) {
    throw new Error('Gunakan tahun awal dan akhir empat digit yang berurutan.')
  }
  if (!key) throw new Error('Set GOOGLE_API_KEY di environment dev terlebih dahulu.')
  const from = startYear + '-01-01'
  const until = (endYear + 1) + '-01-01'
  const url = new URL(endpoint)
  url.search = new URLSearchParams({
    singleEvents: 'true', maxResults: '2500', timeZone: 'Asia/Jakarta',
    timeMin: from + 'T00:00:00+07:00', timeMax: until + 'T00:00:00+07:00',
    fields: 'nextPageToken,items(status,start,end,summary)',
  })
  const dates = new Map()
  for (;;) {
    const response = await request(url, {
      headers: { 'X-Goog-Api-Key': key }, redirect: 'error', signal: AbortSignal.timeout(30000),
    })
    if (!response.ok) throw new Error('Google Calendar HTTP ' + response.status)
    const page = await response.json()
    for (const item of page.items ?? []) {
      if (item.status === 'cancelled' || !item.start?.date) continue
      const name = item.summary?.trim()
      const end = item.end?.date
      if (!name || !end || end <= item.start.date) throw new Error('Event Google tidak lengkap.')
      // All-day events end at the start of the following day.
      let date = item.start.date < from ? from : item.start.date
      while (date < end && date < until) {
        dates.set(date + ':' + name, { date, name })
        date = new Date(Date.parse(date) + 86400000).toISOString().slice(0, 10)
      }
    }
    if (!page.nextPageToken) break
    url.searchParams.set('pageToken', page.nextPageToken)
  }
  const holidays = [...dates.values()].sort((a, b) => a.date.localeCompare(b.date) || a.name.localeCompare(b.name))
  const years = new Set(holidays.map(h => Number(h.date.slice(0, 4))))
  for (let year = startYear; year <= endYear; year++) {
    if (!years.has(year)) throw new Error('Data kosong untuk tahun ' + year + '. Periksa rentang tahun.')
  }
  return { version: 1, startYear, endYear, holidays }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const [start, end, output = 'holidays-' + start + '-' + end + '.json'] = process.argv.slice(2)
  try {
    if (!start || !end || process.argv.length > 5) throw new Error('node scripts/holidays.mjs START_YEAR END_YEAR [output.json]')
    const data = await download(Number(start), Number(end), process.env.GOOGLE_API_KEY)
    await writeFile(output, JSON.stringify(data, null, 2) + '\n', { flag: 'wx' })
    console.log(output, '-', data.holidays.length, 'hari libur. Periksa isinya sebelum impor.')
  } catch (error) {
    console.error(error.code === 'EEXIST' ? 'File sudah ada. Pilih nama output lain.' : error.message)
    process.exitCode = 1
  }
}
