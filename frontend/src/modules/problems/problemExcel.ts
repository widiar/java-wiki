import type { CellValue, SheetData } from 'read-excel-file/browser'
import { parseExcelDate } from '../calendar/piketExcel'
import type { ProblemImportCandidate } from './problems'

type ExcelCell = CellValue | null | undefined

export type ParsedProblemSheet = {
  sheet: string
  items: ProblemImportCandidate[]
  errors: string[]
  matchedHeaders: boolean
}

type ColumnMap = {
  date: number
  problem: number
  category: number
  explanation: number
  solving: number
  pic: number
}

function normHeader(value: ExcelCell): string {
  return value == null ? '' : String(value).trim().toLowerCase().replace(/\s+/g, ' ')
}

function detectHeader(data: SheetData): { headerRow: number; cols: ColumnMap } | null {
  const limit = Math.min(data.length, 10)
  for (let r = 0; r < limit; r++) {
    const row = data[r]
    const cols: ColumnMap = { date: -1, problem: -1, category: -1, explanation: -1, solving: -1, pic: -1 }
    for (let c = 0; c < row.length; c++) {
      const h = normHeader(row[c])
      if (!h) continue
      if (cols.date < 0 && (h === 'tanggal' || h === 'date' || h === 'tgl')) cols.date = c
      else if (cols.problem < 0 && h === 'problem') cols.problem = c
      else if (cols.category < 0 && (h === 'category' || h === 'kategori')) cols.category = c
      else if (cols.explanation < 0 && h.includes('penjelasan')) cols.explanation = c
      else if (cols.solving < 0 && h.includes('solving')) cols.solving = c
      else if (cols.pic < 0 && h === 'pic') cols.pic = c
    }
    if (cols.date >= 0 && cols.problem >= 0 && cols.solving >= 0) {
      return { headerRow: r, cols }
    }
  }
  return null
}

function cellText(value: ExcelCell): string {
  if (value == null) return ''
  if (value instanceof Date && !Number.isNaN(value.getTime())) {
    return parseExcelDate(value) ?? ''
  }
  return String(value).replace(/\r\n?/g, '\n').trim()
}

function stripLeadingStepNumber(text: string, expectedIndex: number): string {
  const match = /^(\d+)\s*[.)]\s+/.exec(text)
  if (match && Number(match[1]) === expectedIndex) {
    return text.slice(match[0].length).trim()
  }
  return text
}

/**
 * Parses one Excel sheet of Handling Problems.
 * Supports blank leading rows/columns and vertically merged cells where continuation rows leave
 * Tanggal/Problem empty and provide the next Solving step.
 */
export function parseProblemSheet(sheet: string, data: SheetData): ParsedProblemSheet {
  const found = detectHeader(data)
  if (!found) {
    return { sheet, items: [], errors: [], matchedHeaders: false }
  }
  const { headerRow, cols } = found
  const items: ProblemImportCandidate[] = []
  const errors: string[] = []
  let current: ProblemImportCandidate | null = null

  for (let r = headerRow + 1; r < data.length; r++) {
    const row = data[r]
    const rowNumber = r + 1
    const rawDate = cols.date >= 0 ? row[cols.date] : null
    const rawTitle = cols.problem >= 0 ? cellText(row[cols.problem]) : ''
    const rawCategory = cols.category >= 0 ? cellText(row[cols.category]) : ''
    const rawExplanation = cols.explanation >= 0 ? cellText(row[cols.explanation]) : ''
    const rawSolving = cols.solving >= 0 ? cellText(row[cols.solving]) : ''
    const rawPic = cols.pic >= 0 ? cellText(row[cols.pic]) : ''

    const dateEmpty = rawDate == null || String(rawDate).trim() === ''
    const allEmpty = dateEmpty && !rawTitle && !rawCategory && !rawExplanation && !rawSolving && !rawPic
    if (allEmpty) continue

    // Continuation row of vertically merged cells: attach next solving step to current problem.
    if (dateEmpty && !rawTitle) {
      if (!current) {
        if (rawSolving) {
          errors.push(`Baris ${rowNumber}: langkah solving muncul sebelum ada baris Problem.`)
        }
        continue
      }
      if (!rawCategory && rawExplanation) {
        current.explanation = current.explanation
          ? `${current.explanation}\n${rawExplanation}`
          : rawExplanation
      }
      if (rawSolving) {
        const cleaned = stripLeadingStepNumber(rawSolving, current.steps.length + 1)
        if (cleaned) current.steps.push(cleaned)
      }
      continue
    }

    const parsedDate = parseExcelDate(rawDate)
    if (!parsedDate) {
      errors.push(`Baris ${rowNumber}: tanggal tidak valid.`)
      current = null
      continue
    }
    if (!rawTitle) {
      errors.push(`Baris ${rowNumber}: kolom Problem wajib diisi.`)
      current = null
      continue
    }
    if (rawTitle.length > 500 || rawCategory.length > 120 || rawPic.length > 120) {
      errors.push(`Baris ${rowNumber}: panjang teks melebihi batas kolom.`)
      current = null
      continue
    }

    const steps: string[] = []
    if (rawSolving) {
      const cleaned = stripLeadingStepNumber(rawSolving, 1)
      if (cleaned) steps.push(cleaned)
    }

    current = {
      rowIndex: rowNumber,
      date: parsedDate,
      title: rawTitle,
      category: rawCategory,
      explanation: rawExplanation,
      pic: rawPic,
      steps,
    }
    items.push(current)
  }

  return { sheet, items, errors, matchedHeaders: true }
}

export async function parseProblemWorkbook(file: File): Promise<ParsedProblemSheet[]> {
  const { default: read } = await import('read-excel-file/browser')
  const buffer = await file.arrayBuffer()
  const sheets = await read(buffer, { trim: false, worker: false })
  return sheets.map(s => parseProblemSheet(s.sheet, s.data))
}
