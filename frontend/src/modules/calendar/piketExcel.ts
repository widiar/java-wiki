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

/** Parses one sheet with columns [weekNo, startDate, endDate, pic1, pic2, pic3]. */
export function parsePiketSheet(sheet: string, data: SheetData): ParsedPiketSheet {
  const entries: PiketEntry[] = []
  const errors: string[] = []
  const nonEmptyRows = data.map((row, index) => ({ row, rowNumber: index + 1 })).filter(r => !isBlankRow(r.row))
  if (!nonEmptyRows.length) return { sheet, entries, errors }

  const first = nonEmptyRows[0]
  const hasHeader = !parseExcelDate(first.row[1]) || !parseExcelDate(first.row[2])
  const body = hasHeader ? nonEmptyRows.slice(1) : nonEmptyRows

  for (const { row, rowNumber } of body) {
    const start = parseExcelDate(row[1])
    const end = parseExcelDate(row[2])
    if (!start || !end) {
      errors.push(`Baris ${rowNumber}: tanggal mulai/selesai tidak valid.`)
      continue
    }
    if (end < start) {
      errors.push(`Baris ${rowNumber}: tanggal selesai (${end}) sebelum tanggal mulai (${start}).`)
      continue
    }
    const weekNo = parseWeekNo(row[0])
    if (weekNo === 'invalid') {
      errors.push(`Baris ${rowNumber}: nomor minggu tidak valid.`)
      continue
    }
    const pic1 = cleanPic(row[3])
    const pic2 = cleanPic(row[4])
    const pic3 = cleanPic(row[5])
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
