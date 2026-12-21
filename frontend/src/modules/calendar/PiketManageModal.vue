<script setup lang="ts">
import { computed, ref } from 'vue'
import { Plus, Shield, Trash2 } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import type { PicNames, PiketEntry, PiketImportResult } from './calendar'
import { diffPiket, parsePiketWorkbook, type ParsedPiketSheet } from './piketExcel'

const props = defineProps<{ piket: PiketEntry[]; picNames: PicNames; busy: boolean }>()
const emit = defineEmits<{ close: []; saved: [notice: string] }>()

const tab = ref<'import' | 'pics'>('import')
const working = ref(false)
const error = ref('')
const locked = computed(() => props.busy || working.value)

// Tab 1: Import Excel (multi-sheet partial upsert)
const fileName = ref('')
const sheets = ref<ParsedPiketSheet[]>([])
const selected = ref<string[]>([])

const selectedEntries = computed(() =>
  sheets.value.filter(s => selected.value.includes(s.sheet)).flatMap(s => s.entries),
)
const selectedErrors = computed(() =>
  sheets.value
    .filter(s => selected.value.includes(s.sheet))
    .flatMap(s => s.errors.map(err => `${s.sheet} — ${err}`)),
)
const preview = computed(() => diffPiket(selectedEntries.value, props.piket))
const canImport = computed(
  () =>
    !locked.value &&
    selectedEntries.value.length > 0 &&
    preview.value.duplicates.length === 0 &&
    selectedErrors.value.length === 0,
)

async function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  error.value = ''
  fileName.value = file.name
  sheets.value = []
  selected.value = []
  working.value = true
  try {
    const parsed = await parsePiketWorkbook(file)
    sheets.value = parsed
    selected.value = parsed.filter(s => s.entries.length > 0 && s.errors.length === 0).map(s => s.sheet)
    if (!parsed.some(s => s.entries.length > 0 || s.errors.length > 0)) {
      error.value = 'Tidak ada baris jadwal piket yang ditemukan di file ini.'
    }
  } catch {
    error.value = 'File Excel tidak dapat dibaca. Pastikan format .xlsx valid.'
  } finally {
    working.value = false
  }
}

async function confirmImport() {
  if (!canImport.value) return
  working.value = true
  error.value = ''
  try {
    const res = await api<PiketImportResult>('calendar/piket/import', 'POST', {
      entries: selectedEntries.value,
    })
    emit('saved', `Piket di-import: ${res.inserted} baru, ${res.updated} update, ${res.unchanged} sama.`)
  } catch (e) {
    error.value = message(e)
  } finally {
    working.value = false
  }
}

// Tab 2: Daftar Nama PIC (initial -> full name)
type PicRow = { initial: string; fullName: string }
const picRows = ref<PicRow[]>(
  Object.entries(props.picNames)
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([initial, fullName]) => ({ initial, fullName })),
)

const missingInitials = computed(() => {
  const configured = new Set(
    picRows.value.map(r => r.initial.trim().toUpperCase()).filter(Boolean),
  )
  const found = new Set<string>()
  for (const row of props.piket) {
    for (const value of [row.pic1, row.pic2, row.pic3]) {
      const init = value.trim().toUpperCase()
      if (init && !configured.has(init)) found.add(init)
    }
  }
  return Array.from(found).sort()
})

function addPicRow(initial = '') {
  picRows.value.push({ initial, fullName: '' })
}
function addMissingInitials() {
  for (const init of missingInitials.value) addPicRow(init)
}
function removePicRow(index: number) {
  picRows.value.splice(index, 1)
}

async function savePics() {
  if (locked.value) return
  error.value = ''
  const names: PicNames = {}
  for (const row of picRows.value) {
    const initial = row.initial.trim().toUpperCase()
    const fullName = row.fullName.trim()
    if (!initial && !fullName) continue
    if (!initial || !fullName) {
      error.value = 'Inisial dan nama lengkap wajib diisi untuk setiap baris.'
      return
    }
    if (initial.length > 32 || fullName.length > 160) {
      error.value = 'Inisial maks. 32 karakter dan nama lengkap maks. 160 karakter.'
      return
    }
    if (names[initial]) {
      error.value = `Inisial duplikat: ${initial}.`
      return
    }
    names[initial] = fullName
  }
  working.value = true
  try {
    await api('calendar/piket/pics', 'POST', { names })
    emit('saved', 'Daftar nama PIC disimpan.')
  } catch (e) {
    error.value = message(e)
  } finally {
    working.value = false
  }
}
</script>

<template>
  <Modal class="calendar-dialog piket-manage-dialog" title="Kelola Piket & PIC" :icon="Shield" :busy="locked" @cancel="emit('close')">
    <div class="piket-tabs" role="tablist" aria-label="Piket management">
      <button type="button" role="tab" :aria-selected="tab === 'import'" :class="{ primary: tab === 'import' }"
        @click="tab = 'import'; error = ''">Import Excel</button>
      <button type="button" role="tab" :aria-selected="tab === 'pics'" :class="{ primary: tab === 'pics' }"
        @click="tab = 'pics'; error = ''">Daftar Nama PIC</button>
    </div>

    <div v-if="tab === 'import'" class="piket-panel">
      <p class="piket-hint">
        Format kolom: <strong>[No/Minggu, Start Date, End Date, PIC 1, PIC 2, PIC 3]</strong> (baris 1 header).
        Hanya periode di sheet terpilih yang akan di-insert/update; minggu lain tetap aman.
      </p>
      <label class="file-label">Pilih file Excel (.xlsx)
        <input type="file" accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
          :disabled="locked" @change="chooseFile" />
      </label>

      <template v-if="sheets.length">
        <strong class="sub-head">{{ fileName }} — Pilih sheet tahun:</strong>
        <div class="sheet-checks">
          <label v-for="s in sheets" :key="s.sheet" class="sheet-chip">
            <input type="checkbox" v-model="selected" :value="s.sheet" :disabled="locked || (!s.entries.length && !s.errors.length)" />
            <span>{{ s.sheet }}</span>
            <small>({{ s.entries.length }} baris{{ s.errors.length ? `, ${s.errors.length} error` : '' }})</small>
          </label>
        </div>

        <div v-if="selectedEntries.length" class="piket-summary">
          <span class="pill add">+{{ preview.inserted }} baru</span>
          <span class="pill upd">{{ preview.updated }} update</span>
          <span class="pill">{{ preview.unchanged }} sama</span>
        </div>

        <ul v-if="preview.duplicates.length" class="piket-errors" role="alert">
          <li>Rentang tanggal duplikat di sheet terpilih: {{ preview.duplicates.join(', ') }}</li>
        </ul>
        <ul v-if="selectedErrors.length" class="piket-errors" role="alert">
          <li v-for="(err, idx) in selectedErrors.slice(0, 8)" :key="idx">{{ err }}</li>
          <li v-if="selectedErrors.length > 8">…dan {{ selectedErrors.length - 8 }} error lainnya.</li>
        </ul>
      </template>

      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="locked" @click="emit('close')">Tutup</button>
        <button type="button" class="primary" :disabled="!canImport" @click="confirmImport">Konfirmasi Import</button>
      </div>
    </div>

    <form v-else class="piket-panel" @submit.prevent="savePics">
      <p class="piket-hint">Mapping inisial Excel ke nama lengkap yang tampil di modal detail piket (terlihat juga oleh guest &amp; KLA).</p>

      <div v-if="missingInitials.length" class="missing-box">
        <span>Inisial belum punya nama: <strong>{{ missingInitials.join(', ') }}</strong></span>
        <button type="button" class="btn-link" :disabled="locked" @click="addMissingInitials">Tambahkan semua</button>
      </div>

      <div class="pic-rows">
        <div v-for="(row, idx) in picRows" :key="idx" class="pic-row">
          <input v-model="row.initial" placeholder="Inisial" aria-label="Inisial PIC" maxlength="32" :disabled="locked" />
          <input v-model="row.fullName" placeholder="Nama lengkap" aria-label="Nama lengkap PIC" maxlength="160" :disabled="locked" />
          <button type="button" title="Hapus PIC" aria-label="Hapus PIC" :disabled="locked" @click="removePicRow(idx)">
            <Trash2 :size="16" aria-hidden="true" />
          </button>
        </div>
        <p v-if="!picRows.length" class="piket-hint">Belum ada daftar nama PIC.</p>
      </div>

      <button type="button" class="add-pic" :disabled="locked" @click="addPicRow()">
        <Plus :size="16" aria-hidden="true" />Tambah PIC
      </button>

      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="locked" @click="emit('close')">Tutup</button>
        <button type="submit" class="primary" :disabled="locked">Simpan Nama PIC</button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.piket-manage-dialog { width: min(36rem, 94vw); }
.piket-tabs { display: flex; gap: .4rem; border-bottom: 1px solid var(--line); padding-bottom: .65rem; margin-bottom: .9rem; }
.piket-tabs button { padding: .45rem .8rem; font-size: .875rem; border: 1px solid var(--line); }
.piket-panel { display: grid; gap: .7rem; }
.piket-hint { margin: 0; font-size: .85rem; color: var(--muted); line-height: 1.45; }
.sub-head { font-size: .875rem; }
.file-label { display: grid; gap: .3rem; font-size: .875rem; }
.sheet-checks { display: flex; flex-wrap: wrap; gap: .45rem; }
.sheet-chip {
  display: inline-flex; align-items: center; gap: .35rem; padding: .35rem .65rem;
  border: 1px solid var(--line); border-radius: .5rem; background: var(--panel); font-size: .85rem;
}
.sheet-chip small { color: var(--muted); }
.piket-summary { display: flex; flex-wrap: wrap; gap: .45rem; }
.pill {
  padding: .2rem .6rem; border-radius: 1rem; font-size: .8rem; font-weight: 600;
  border: 1px solid var(--line); background: var(--panel);
}
.pill.add { color: #06755e; border-color: #06755e66; }
.pill.upd { color: #a34d0c; border-color: #a34d0c66; }
.workspace[data-theme=dark] .pill.add { color: #84dec7; border-color: #84dec766; }
.workspace[data-theme=dark] .pill.upd { color: #ffbc80; border-color: #ffbc8066; }
.piket-errors { margin: 0; padding-left: 1.1rem; color: #b22c4e; font-size: .83rem; }
.workspace[data-theme=dark] .piket-errors { color: #ff9eb1; }
.missing-box {
  display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: .5rem;
  padding: .6rem .75rem; border-radius: .55rem; background: var(--tint); font-size: .83rem;
}
.btn-link { color: var(--accent); font-weight: 600; padding: .25rem .45rem; font-size: .82rem; }
.pic-rows { display: grid; gap: .4rem; max-height: 15rem; overflow-y: auto; }
.pic-row { display: grid; grid-template-columns: 7rem minmax(0, 1fr) auto; gap: .45rem; align-items: center; }
.pic-row input { margin: 0; }
.add-pic { justify-self: start; border: 1px dashed var(--line); padding: .4rem .75rem; font-size: .85rem; }
</style>
