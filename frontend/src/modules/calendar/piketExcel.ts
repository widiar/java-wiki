import type { CellValue, Row, SheetData } from 'read-excel-file/browser'
import type { PiketEntry } from './calendar'

type ExcelCell = CellValue | null | undefined

export type ParsedPiketSheet = {
  sheet: string
  entries: PiketEntry[]
  errors: string[]
}

export type PiketDiff = {
  inserted: number
  updated: number
  unchanged: number
  duplicates: string[]
}

function validYmd(year: number, month: number, day: number): string | null {
  if (year < 1000 || year > 9998 || month < 1 || month > 12 || day < 1 || day > 31) return null
  const date = new Date(Date.UTC(year, month - 1, day))
  if (
    date.getUTCFullYear() !== year ||
    date.getUTCMonth() + 1 !== month ||
    date.getUTCDate() !== day
  ) {
    return null
  }
  return [
    String(year).padStart(4, '0'),
    String(month).padStart(2, '0'),
    String(day).padStart(2, '0'),
  ].join('-')
}

export function parseExcelDate(value: ExcelCell): string | null {
  if (value instanceof Date && !Number.isNaN(value.getTime())) {
    return validYmd(value.getUTCFullYear(), value.getUTCMonth() + 1, value.getUTCDate())
  }
  if (typeof value !== 'string') return null
  const text = value.trim()
  if (!text) return null
  const ymd = /^(\d{4})[/-](\d{1,2})[/-](\d{1,2})$/.exec(text)
  if (ymd) return validYmd(Number(ymd[1]), Number(ymd[2]), Number(ymd[3]))
  const dmy = /^(\d{1,2})[/-](\d{1,2})[/-](\d{4})$/.exec(text)
  if (dmy) return validYmd(Number(dmy[3]), Number(dmy[2]), Number(dmy[1]))
  return null
}

function cleanPic(value: ExcelCell): string {
  return value == null ? '' : String(value).trim().toUpperCase()
}

function parseWeekNo(value: ExcelCell): number | null | 'invalid' {
  if (value == null || String(value).trim() === '') return null
  const num = Number(String(value).trim())
  if (!Number.isInteger(num) || num <= 0) return 'invalid'
  return num
}

function isBlankRow(row: Row): boolean {
  return row.every(cell => cell == null || String(cell).trim() === '')
}

type PiketColumns = {
  week: number
  start: number
  end: number
  pic1: number
  pic2: number
  pic3: number
}

function normHeader(value: ExcelCell): string {
  return value == null ? '' : String(value).trim().toLowerCase().replace(/\s+/g, ' ')
}

function detectPiketHeader(data: SheetData): { headerRow: number; cols: PiketColumns } | null {
  const limit = Math.min(data.length, 15)
  for (let r = 0; r < limit; r++) {
    const row = data[r]
    const cols: PiketColumns = { week: -1, start: -1, end: -1, pic1: -1, pic2: -1, pic3: -1 }
    for (let c = 0; c < row.length; c++) {
      const h = normHeader(row[c])
      if (!h) continue
      if (cols.week < 0 && (h === 'no' || h === 'no.' || h === 'week' || h === 'minggu')) cols.week = c
      else if (cols.start < 0 && (h === 'start date' || h === 'start' || h === 'tgl mulai' || h === 'tanggal mulai')) cols.start = c
      else if (cols.end < 0 && (h === 'end date' || h === 'end' || h === 'tgl selesai' || h === 'tanggal selesai')) cols.end = c
      else if (cols.pic1 < 0 && (h === 'pic 1' || h === 'pic1')) cols.pic1 = c
      else if (cols.pic2 < 0 && (h === 'pic 2' || h === 'pic2')) cols.pic2 = c
      else if (cols.pic3 < 0 && (h === 'pic 3' || h === 'pic3')) cols.pic3 = c
    }
    if (cols.start >= 0 && cols.end >= 0) {
      if (cols.week < 0 && cols.start > 0) cols.week = cols.start - 1
      if (cols.pic1 < 0) cols.pic1 = cols.end + 1
      if (cols.pic2 < 0) cols.pic2 = cols.end + 2
      if (cols.pic3 < 0) cols.pic3 = cols.end + 3
      return { headerRow: r, cols }
    }
  }
  return null
}

function isLegendRow(row: Row, cols: PiketColumns): boolean {
  if (parseExcelDate(row[cols.start]) || parseExcelDate(row[cols.end])) return false
  return row.some(cell => cell != null && /^(legend|keterangan|catatan|notes?)\b/i.test(String(cell).trim()))
}

/** Parses one sheet with columns [weekNo, startDate, endDate, pic1, pic2, pic3]. */
export function parsePiketSheet(sheet: string, data: SheetData): ParsedPiketSheet {
  const entries: PiketEntry[] = []
  const errors: string[] = []
  if (!data.length) return { sheet, entries, errors }

  const detected = detectPiketHeader(data)
  let cols: PiketColumns
  let startIndex: number

  if (detected) {
    cols = detected.cols
    startIndex = detected.headerRow + 1
  } else {
    cols = { week: 0, start: 1, end: 2, pic1: 3, pic2: 4, pic3: 5 }
    startIndex = data.findIndex(row => !isBlankRow(row) && !!parseExcelDate(row[1]) && !!parseExcelDate(row[2]))
    if (startIndex < 0) return { sheet, entries, errors }
  }

  let sawBlankAfterData = false
  for (let i = startIndex; i < data.length; i++) {
    const row = data[i]
    const rowNumber = i + 1
    if (isBlankRow(row)) {
      if (entries.length > 0) sawBlankAfterData = true
      continue
    }
    if (isLegendRow(row, cols)) break

    const start = parseExcelDate(row[cols.start])
    const end = parseExcelDate(row[cols.end])
    const pic1 = cleanPic(row[cols.pic1])
    const pic2 = cleanPic(row[cols.pic2])
    const pic3 = cleanPic(row[cols.pic3])

    if (sawBlankAfterData && !start && !end && !pic1 && !pic2 && !pic3) break

    if (!start || !end) {
      errors.push(`Baris ${rowNumber}: tanggal mulai/selesai tidak valid.`)
      continue
    }
    if (end < start) {
      errors.push(`Baris ${rowNumber}: tanggal selesai (${end}) sebelum tanggal mulai (${start}).`)
      continue
    }
    const weekNo = cols.week >= 0 ? parseWeekNo(row[cols.week]) : null
    if (weekNo === 'invalid') {
      errors.push(`Baris ${rowNumber}: nomor minggu tidak valid.`)
      continue
    }
    if (!pic1 && !pic2 && !pic3) {
      errors.push(`Baris ${rowNumber}: minimal satu PIC harus diisi.`)
      continue
    }
    if (pic1.length > 32 || pic2.length > 32 || pic3.length > 32) {
      errors.push(`Baris ${rowNumber}: inisial PIC maksimal 32 karakter.`)
      continue
    }
    entries.push({ start, end, weekNo, pic1, pic2, pic3 })
  }
  return { sheet, entries, errors }
}

export async function parsePiketWorkbook(file: File): Promise<ParsedPiketSheet[]> {
  const { default: read } = await import('read-excel-file/browser')
  const buffer = await file.arrayBuffer()
  const sheets = await read(buffer, { trim: true, worker: false })
  return sheets.map(s => parsePiketSheet(s.sheet, s.data))
}

function sameEntry(a: PiketEntry, b: PiketEntry): boolean {
  return (
    a.start === b.start &&
    a.end === b.end &&
    a.weekNo === b.weekNo &&
    a.pic1 === b.pic1 &&
    a.pic2 === b.pic2 &&
    a.pic3 === b.pic3
  )
}

/** Computes partial-upsert preview counts and detects duplicate date ranges in the selected sheets. */
export function diffPiket(incoming: PiketEntry[], existing: PiketEntry[]): PiketDiff {
  const current = new Map(existing.map(e => [`${e.start}:${e.end}`, e]))
  const seen = new Set<string>()
  const duplicates: string[] = []
  let inserted = 0
  let updated = 0
  let unchanged = 0
  for (const entry of incoming) {
    const key = `${entry.start}:${entry.end}`
    if (seen.has(key)) {
      if (!duplicates.includes(`${entry.start} – ${entry.end}`)) {
        duplicates.push(`${entry.start} – ${entry.end}`)
      }
      continue
    }
    seen.add(key)
    const match = current.get(key)
    if (!match) inserted++
    else if (sameEntry(match, entry)) unchanged++
    else updated++
  }
  return { inserted, updated, unchanged, duplicates }
}
