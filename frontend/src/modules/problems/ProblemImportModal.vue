<script setup lang="ts">
import { computed, ref } from 'vue'
import { AlertTriangle, FileSpreadsheet } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { api, message, RequestError } from '../wiki/api'
import { parseProblemWorkbook, type ParsedProblemSheet } from './problemExcel'
import type { ProblemImportPreview, ProblemImportResult } from './problems'

const emit = defineEmits<{ close: []; imported: [notice: string] }>()

const fileName = ref('')
const sheets = ref<ParsedProblemSheet[]>([])
const selectedSheet = ref('')
const preview = ref<ProblemImportPreview>()
const decisions = ref<Record<number, 'skip' | 'update'>>({})
const busy = ref(false)
const error = ref('')
const notice = ref('')

const matchedSheets = computed(() => sheets.value.filter(s => s.matchedHeaders))
const activeSheet = computed(() => matchedSheets.value.find(s => s.sheet === selectedSheet.value))

const skipCount = computed(() =>
  (preview.value?.conflicts ?? []).filter(c => (decisions.value[c.rowIndex] ?? 'skip') === 'skip').length,
)
const updateCount = computed(() =>
  (preview.value?.conflicts ?? []).filter(c => decisions.value[c.rowIndex] === 'update').length,
)
const canApply = computed(() =>
  !busy.value &&
  !!activeSheet.value &&
  activeSheet.value.items.length > 0 &&
  activeSheet.value.errors.length === 0 &&
  !!preview.value &&
  preview.value.duplicatesInFile.length === 0,
)

async function runPreview(sheet?: ParsedProblemSheet) {
  preview.value = undefined
  decisions.value = {}
  error.value = ''
  if (!sheet || !sheet.items.length || sheet.errors.length > 0) return
  busy.value = true
  try {
    const result = await api<ProblemImportPreview>('problems/import/preview', 'POST', sheet.items)
    preview.value = result
    const next: Record<number, 'skip' | 'update'> = {}
    for (const conflict of result.conflicts) next[conflict.rowIndex] = 'skip'
    decisions.value = next
  } catch (e) {
    error.value = message(e)
  } finally {
    busy.value = false
  }
}

async function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  fileName.value = file.name
  sheets.value = []
  selectedSheet.value = ''
  preview.value = undefined
  decisions.value = {}
  error.value = ''
  notice.value = ''
  busy.value = true
  try {
    const parsed = await parseProblemWorkbook(file)
    sheets.value = parsed
    const valid = parsed.filter(s => s.matchedHeaders)
    if (!valid.length) {
      error.value = 'Tidak ditemukan sheet dengan header Tanggal, Problem, dan Solving.'
      return
    }
    selectedSheet.value = valid[0].sheet
  } catch {
    error.value = 'File Excel tidak dapat dibaca. Pastikan format .xlsx valid.'
    return
  } finally {
    busy.value = false
  }
  await runPreview(activeSheet.value)
}

async function selectSheet(name: string) {
  selectedSheet.value = name
  notice.value = ''
  await runPreview(activeSheet.value)
}

function setAll(action: 'skip' | 'update') {
  if (!preview.value) return
  const next: Record<number, 'skip' | 'update'> = {}
  for (const conflict of preview.value.conflicts) next[conflict.rowIndex] = action
  decisions.value = next
}

async function confirmImport() {
  if (!canApply.value || !activeSheet.value || !preview.value) return
  busy.value = true
  error.value = ''
  notice.value = ''
  try {
    const decisionList = preview.value.conflicts.map(c => ({
      rowIndex: c.rowIndex,
      action: decisions.value[c.rowIndex] ?? 'skip',
    }))
    const res = await api<ProblemImportResult>('problems/import', 'POST', {
      items: activeSheet.value.items,
      decisions: decisionList,
    })
    emit('imported', `Import selesai: ${res.inserted} baru, ${res.updated} ditimpa, ${res.skipped} dilewati.`)
  } catch (e) {
    if (e instanceof RequestError && e.status === 409) {
      notice.value = 'Data berubah saat review. Konflik dicek ulang — silakan periksa kembali.'
      busy.value = false
      await runPreview(activeSheet.value)
      return
    }
    error.value = message(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <Modal class="import-dialog" title="Import Handling Problem (.xlsx)" :icon="FileSpreadsheet" :busy="busy" @cancel="emit('close')">
    <div class="import-body">
      <p class="import-hint">
        Header otomatis terdeteksi: <strong>Tanggal, Problem, Category, Penjelasan Problem, Solving problem, PIC</strong>.
        Baris solving hasil merge akan digabung menjadi langkah bernomor pada problem yang sama.
      </p>

      <label class="file-picker">Pilih file Excel (.xlsx)
        <input type="file" accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          :disabled="busy" @change="chooseFile" />
      </label>

      <label v-if="matchedSheets.length > 1">Sheet
        <select :value="selectedSheet" :disabled="busy" @change="selectSheet(($event.target as HTMLSelectElement).value)">
          <option v-for="s in matchedSheets" :key="s.sheet" :value="s.sheet">
            {{ s.sheet }} ({{ s.items.length }} problem)
          </option>
        </select>
      </label>

      <p v-if="busy" role="status">Memproses file Excel…</p>
      <p v-if="notice" class="conflict-notice" role="status">{{ notice }}</p>

      <template v-if="activeSheet">
        <div class="sheet-meta">
          <strong>{{ fileName }} · {{ activeSheet.sheet }}</strong>
          <span>{{ activeSheet.items.length }} problem terbaca</span>
        </div>

        <ul v-if="activeSheet.errors.length" class="import-errors" role="alert">
          <li v-for="(err, idx) in activeSheet.errors.slice(0, 8)" :key="idx">{{ err }}</li>
          <li v-if="activeSheet.errors.length > 8">…dan {{ activeSheet.errors.length - 8 }} error lainnya.</li>
        </ul>

        <template v-if="preview">
          <div class="summary-pills">
            <span class="pill add">+{{ preview.readyCount }} baru</span>
            <span class="pill warn">{{ preview.conflicts.length }} konflik</span>
            <span v-if="preview.duplicatesInFile.length" class="pill err">
              {{ preview.duplicatesInFile.length }} duplikat di file
            </span>
          </div>

          <div v-if="preview.duplicatesInFile.length" class="dup-box" role="alert">
            <strong>Duplikat ditemukan di dalam file Excel (perbaiki file sebelum import):</strong>
            <ul>
              <li v-for="dup in preview.duplicatesInFile" :key="dup.rowIndex">
                Baris {{ dup.rowIndex }} sama dengan baris {{ dup.firstRowIndex }}: {{ dup.date }} · {{ dup.title }}
              </li>
            </ul>
          </div>

          <div v-if="preview.conflicts.length" class="conflicts-box">
            <div class="conflicts-head">
              <strong>Review Konflik (Tanggal + Problem sama)</strong>
              <div class="bulk-btns">
                <button type="button" :disabled="busy" @click="setAll('skip')">Lewati semua</button>
                <button type="button" :disabled="busy" @click="setAll('update')">Timpa semua</button>
              </div>
            </div>

            <div v-for="conflict in preview.conflicts" :key="conflict.rowIndex" class="conflict-card">
              <div class="conflict-info">
                <div class="conflict-title">
                  <span>{{ conflict.date }}</span> · <strong>{{ conflict.title }}</strong>
                </div>
                <div class="conflict-compare">
                  <span>DB: {{ conflict.existingStepCount }} step, {{ conflict.existingCategory || 'tanpa kategori' }}, PIC {{ conflict.existingPic || '—' }}</span>
                  <span>→ Excel: {{ conflict.incomingStepCount }} step, {{ conflict.incomingCategory || 'tanpa kategori' }}, PIC {{ conflict.incomingPic || '—' }}</span>
                </div>
                <div v-if="conflict.existingHasImages" class="img-warn">
                  <AlertTriangle :size="14" aria-hidden="true" />
                  <span>Data lama punya lampiran gambar — memilih Timpa akan menghapus lampiran gambar lama.</span>
                </div>
              </div>
              <div class="decision-toggle" role="group" :aria-label="'Tindakan untuk ' + conflict.title">
                <button type="button" :class="{ selected: (decisions[conflict.rowIndex] ?? 'skip') === 'skip' }"
                  @click="decisions[conflict.rowIndex] = 'skip'">Lewati</button>
                <button type="button" :class="{ selected: decisions[conflict.rowIndex] === 'update' }"
                  @click="decisions[conflict.rowIndex] = 'update'">Timpa</button>
              </div>
            </div>
          </div>
        </template>
      </template>

      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy" @click="emit('close')">Batal</button>
        <button type="button" class="primary" :disabled="!canApply" @click="confirmImport">
          Konfirmasi Import
          <template v-if="preview"> ({{ preview.readyCount }} baru, {{ updateCount }} timpa, {{ skipCount }} lewati)</template>
        </button>
      </div>
    </div>
  </Modal>
</template>

<style scoped>
.import-dialog { width: min(46rem, 95vw); max-height: 92dvh; overflow-y: auto; }
.import-body { display: grid; gap: .75rem; }
.import-hint { margin: 0; font-size: .85rem; color: var(--muted); line-height: 1.45; }
.file-picker { display: grid; gap: .3rem; font-size: .88rem; }
.sheet-meta { display: flex; justify-content: space-between; align-items: center; gap: .5rem; flex-wrap: wrap; font-size: .88rem; }
.summary-pills { display: flex; flex-wrap: wrap; gap: .45rem; }
.pill {
  padding: .2rem .6rem; border-radius: 1rem; font-size: .8rem; font-weight: 600;
  border: 1px solid var(--line); background: var(--panel);
}
.pill.add { color: #06755e; border-color: #06755e66; }
.pill.warn { color: #a34d0c; border-color: #a34d0c66; }
.pill.err { color: #b22c4e; border-color: #b22c4e66; }
.workspace[data-theme=dark] .pill.add { color: #84dec7; }
.workspace[data-theme=dark] .pill.warn { color: #ffbc80; }
.workspace[data-theme=dark] .pill.err { color: #ff9eb1; }
.import-errors, .dup-box {
  margin: 0; padding: .65rem .85rem; border-radius: .55rem; font-size: .84rem;
  border: 1px solid #b22c4e66; background: #fff1f2; color: #8b1e39;
}
.workspace[data-theme=dark] .import-errors, .workspace[data-theme=dark] .dup-box {
  background: #372431; color: #ff9eb1;
}
.dup-box ul { margin: .35rem 0 0; padding-left: 1.15rem; }
.conflict-notice { margin: 0; padding: .5rem .75rem; border-radius: .45rem; background: var(--tint); font-size: .85rem; }
.conflicts-box { display: grid; gap: .55rem; }
.conflicts-head { display: flex; justify-content: space-between; align-items: center; gap: .5rem; flex-wrap: wrap; font-size: .88rem; }
.bulk-btns { display: flex; gap: .35rem; }
.bulk-btns button { padding: .3rem .6rem; font-size: .8rem; border: 1px solid var(--line); }
.conflict-card {
  display: flex; justify-content: space-between; align-items: flex-start; gap: .75rem; flex-wrap: wrap;
  padding: .65rem .75rem; border-radius: .55rem; border: 1px solid var(--line); background: var(--panel);
}
.conflict-info { flex: 1 1 16rem; min-width: 0; font-size: .84rem; display: grid; gap: .25rem; }
.conflict-title span { font-variant-numeric: tabular-nums; color: var(--muted); }
.conflict-compare { display: flex; flex-direction: column; gap: .12rem; font-size: .79rem; color: var(--muted); }
.img-warn { display: flex; align-items: center; gap: .35rem; font-size: .78rem; color: #a34d0c; font-weight: 600; }
.workspace[data-theme=dark] .img-warn { color: #ffbc80; }
.decision-toggle { display: inline-flex; gap: .2rem; padding: .2rem; border-radius: .5rem; border: 1px solid var(--line); background: var(--paper); }
.decision-toggle button { padding: .3rem .65rem; font-size: .8rem; border-radius: .35rem; }
.decision-toggle button.selected { background: var(--accent); color: var(--paper); }
</style>
