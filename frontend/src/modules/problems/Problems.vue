<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ChevronLeft, ChevronRight, Copy, FileSpreadsheet, Image as ImageIcon, Pencil, Plus, Search, Trash2 } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import Toast from '../../shared/Toast.vue'
import { api, message } from '../wiki/api'
import ImageStrip from './ImageStrip.vue'
import ProblemForm from './ProblemForm.vue'
import ProblemImportModal from './ProblemImportModal.vue'
import type { ProblemItem } from './problems'

const emit = defineEmits<{ dirty: [value: boolean] }>()

const items = ref<ProblemItem[]>([])
const loading = ref(false)
const error = ref('')
const notice = ref('')

const search = ref('')
const categoryFilter = ref('')
const picFilter = ref('')
const fromDate = ref('')
const toDate = ref('')
const pageSizes = [10, 20, 50]
const pageSize = ref(10)
const page = ref(1)

const selectedId = ref<number>()
const formOpen = ref(false)
const editing = ref<ProblemItem>()
const importing = ref(false)
const deleting = ref<ProblemItem>()
const deletingBusy = ref(false)
const lightboxUrl = ref('')

const categories = computed(() =>
  Array.from(new Set(items.value.map(i => i.category.trim()).filter(Boolean))).sort((a, b) => a.localeCompare(b)),
)
const pics = computed(() =>
  Array.from(new Set(items.value.map(i => i.pic.trim()).filter(Boolean))).sort((a, b) => a.localeCompare(b)),
)

const hasFilters = computed(() =>
  Boolean(search.value.trim() || categoryFilter.value || picFilter.value || fromDate.value || toDate.value),
)

const filtered = computed(() => {
  const q = search.value.trim().toLowerCase()
  return items.value.filter(item => {
    if (categoryFilter.value && item.category !== categoryFilter.value) return false
    if (picFilter.value && item.pic !== picFilter.value) return false
    if (fromDate.value && item.date < fromDate.value) return false
    if (toDate.value && item.date > toDate.value) return false
    if (!q) return true
    const haystack = [
      item.date,
      item.title,
      item.category,
      item.explanation,
      item.pic,
      ...item.steps.map(s => s.text),
    ].join('\n').toLowerCase()
    return haystack.includes(q)
  })
})

const totalPages = computed(() => Math.max(1, Math.ceil(filtered.value.length / pageSize.value)))
const currentPage = computed(() => Math.min(page.value, totalPages.value))
const paged = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filtered.value.slice(start, start + pageSize.value)
})
const pageRange = computed(() => {
  if (!filtered.value.length) return { start: 0, end: 0 }
  const start = (currentPage.value - 1) * pageSize.value + 1
  return { start, end: Math.min(filtered.value.length, start + paged.value.length - 1) }
})
watch([search, categoryFilter, picFilter, fromDate, toDate, pageSize], () => {
  page.value = 1
})

const selected = computed(() =>
  filtered.value.find(item => item.id === selectedId.value) ?? paged.value[0],
)

function imageCount(item: ProblemItem): number {
  return item.explanationImages.length + item.steps.reduce((sum, step) => sum + step.images.length, 0)
}

function resetFilters() {
  search.value = ''
  categoryFilter.value = ''
  picFilter.value = ''
  fromDate.value = ''
  toDate.value = ''
}

function resolveImageUrl(id: string): string {
  return '/api/images/' + id
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    items.value = await api<ProblemItem[]>('problems')
    if (!selectedId.value && items.value.length) selectedId.value = items.value[0].id
  } catch (e) {
    error.value = message(e)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = undefined
  formOpen.value = true
}

function openEdit(item: ProblemItem) {
  editing.value = item
  formOpen.value = true
}

async function onSaved(item: ProblemItem) {
  formOpen.value = false
  editing.value = undefined
  selectedId.value = item.id
  notice.value = 'Problem disimpan.'
  await load()
  const idx = filtered.value.findIndex(entry => entry.id === item.id)
  page.value = idx >= 0 ? Math.floor(idx / pageSize.value) + 1 : 1
}

async function onImported(text: string) {
  importing.value = false
  notice.value = text
  await load()
}

async function confirmDelete() {
  if (!deleting.value || deletingBusy.value) return
  deletingBusy.value = true
  error.value = ''
  try {
    const id = deleting.value.id
    await api('problems/' + id, 'DELETE')
    deleting.value = undefined
    if (selectedId.value === id) selectedId.value = undefined
    notice.value = 'Problem dihapus.'
    await load()
  } catch (e) {
    error.value = message(e)
  } finally {
    deletingBusy.value = false
  }
}

async function copyStep(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    notice.value = 'Teks langkah disalin.'
  } catch {
    notice.value = 'Gagal menyalin teks.'
  }
}

onMounted(load)
</script>

<template>
  <section class="problems-page">
    <div class="problems-header">
      <h1>Handling Problem</h1>
      <div class="header-btns">
        <button type="button" @click="importing = true">
          <FileSpreadsheet :size="16" aria-hidden="true" />Import Excel
        </button>
        <button type="button" class="primary" @click="openCreate">
          <Plus :size="16" aria-hidden="true" />Tambah Problem
        </button>
      </div>
    </div>

    <div class="filter-bar">
      <label class="search-box">
        <Search :size="15" aria-hidden="true" />
        <input v-model="search" type="search" aria-label="Cari problem"
          placeholder="Cari error, stacktrace, penjelasan, atau solusi…" />
      </label>
      <select v-model="categoryFilter" aria-label="Filter category">
        <option value="">Semua Category</option>
        <option v-for="cat in categories" :key="cat" :value="cat">{{ cat }}</option>
      </select>
      <select v-model="picFilter" aria-label="Filter PIC">
        <option value="">Semua PIC</option>
        <option v-for="p in pics" :key="p" :value="p">{{ p }}</option>
      </select>
      <input v-model="fromDate" type="date" aria-label="Dari tanggal" />
      <input v-model="toDate" type="date" aria-label="Sampai tanggal" />
      <button v-if="hasFilters" type="button" class="reset-btn" @click="resetFilters">Reset</button>
    </div>

    <p v-if="loading" role="status">Memuat data…</p>
    <p v-if="error && !deleting" role="alert">{{ error }}</p>

    <div class="table-wrap">
      <table class="problems-table">
        <thead>
          <tr>
            <th>Tanggal</th>
            <th>Problem</th>
            <th>Category</th>
            <th>Solving</th>
            <th>PIC</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="item in paged" :key="item.id"
            :class="{ active: selected?.id === item.id }"
            @click="selectedId = item.id">
            <td class="col-date">{{ item.date }}</td>
            <td>
              <strong class="prob-title">{{ item.title }}</strong>
              <span v-if="item.explanation" class="prob-excerpt">{{ item.explanation }}</span>
            </td>
            <td><span v-if="item.category" class="cat-badge">{{ item.category }}</span><span v-else class="muted">—</span></td>
            <td class="col-steps">
              <span>{{ item.steps.length }} step</span>
              <span v-if="imageCount(item)" class="img-count" :title="imageCount(item) + ' gambar'">
                <ImageIcon :size="13" aria-hidden="true" />{{ imageCount(item) }}
              </span>
            </td>
            <td><span v-if="item.pic" class="pic-chip">{{ item.pic }}</span><span v-else class="muted">—</span></td>
          </tr>
          <tr v-if="!loading && !filtered.length">
            <td colspan="5" class="empty-cell">
              {{ items.length ? 'Tidak ada problem yang cocok dengan filter.' : 'Belum ada data Handling Problem. Tambah manual atau import Excel.' }}
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="filtered.length" class="pagination-bar">
      <span class="page-summary">Menampilkan {{ pageRange.start }}–{{ pageRange.end }} dari {{ filtered.length }}</span>
      <div class="page-controls">
        <select v-model.number="pageSize" aria-label="Baris per halaman">
          <option v-for="size in pageSizes" :key="size" :value="size">{{ size }} / halaman</option>
        </select>
        <button type="button" aria-label="Halaman sebelumnya" :disabled="currentPage <= 1" @click="page = currentPage - 1">
          <ChevronLeft :size="16" aria-hidden="true" />
        </button>
        <span class="page-indicator">{{ currentPage }} / {{ totalPages }}</span>
        <button type="button" aria-label="Halaman berikutnya" :disabled="currentPage >= totalPages" @click="page = currentPage + 1">
          <ChevronRight :size="16" aria-hidden="true" />
        </button>
      </div>
    </div>

    <article v-if="selected" class="problem-detail">
      <div class="detail-header">
        <div>
          <h2>{{ selected.title }}</h2>
          <div class="detail-meta">
            <span class="col-date">{{ selected.date }}</span>
            <span v-if="selected.category" class="cat-badge">{{ selected.category }}</span>
            <span v-if="selected.pic" class="pic-chip">PIC: {{ selected.pic }}</span>
          </div>
        </div>
        <div class="detail-actions">
          <button type="button" @click="openEdit(selected)">
            <Pencil :size="15" aria-hidden="true" />Edit
          </button>
          <button type="button" class="danger-btn" @click="deleting = selected; error = ''">
            <Trash2 :size="15" aria-hidden="true" />Hapus
          </button>
        </div>
      </div>

      <section class="detail-block">
        <h3>Penjelasan Problem</h3>
        <p v-if="selected.explanation" class="preserve">{{ selected.explanation }}</p>
        <p v-else class="muted">Tidak ada penjelasan tambahan.</p>
        <ImageStrip :images="selected.explanationImages" :resolve-url="resolveImageUrl" @preview="lightboxUrl = $event" />
      </section>

      <section class="detail-block">
        <h3>Solving Problem ({{ selected.steps.length }} langkah)</h3>
        <ol v-if="selected.steps.length" class="steps-list">
          <li v-for="(step, idx) in selected.steps" :key="idx" class="step-card">
            <span class="step-num">{{ idx + 1 }}</span>
            <div class="step-content">
              <div class="step-text-row">
                <p v-if="step.text" class="preserve">{{ step.text }}</p>
                <button v-if="step.text" type="button" class="copy-btn" aria-label="Salin langkah" title="Salin teks"
                  @click="copyStep(step.text)">
                  <Copy :size="14" aria-hidden="true" />
                </button>
              </div>
              <ImageStrip :images="step.images" :resolve-url="resolveImageUrl" @preview="lightboxUrl = $event" />
            </div>
          </li>
        </ol>
        <p v-else class="muted">Belum ada langkah penyelesaian.</p>
      </section>
    </article>

    <ProblemForm v-if="formOpen" :initial="editing" :categories="categories"
      @close="formOpen = false; editing = undefined"
      @saved="onSaved"
      @dirty="emit('dirty', $event)"
      @preview="lightboxUrl = $event" />

    <ProblemImportModal v-if="importing" @close="importing = false" @imported="onImported" />

    <Modal v-if="deleting" title="Hapus Problem?" :busy="deletingBusy" @cancel="deleting = undefined; error = ''">
      <p>{{ deleting.date }} · {{ deleting.title }}</p>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="deletingBusy" @click="deleting = undefined; error = ''">Batal</button>
        <button type="button" class="primary" :disabled="deletingBusy" @click="confirmDelete">Hapus</button>
      </div>
    </Modal>

    <Modal v-if="lightboxUrl" class="lightbox-dialog" title="Preview Gambar" @cancel="lightboxUrl = ''">
      <img class="lightbox-img" :src="lightboxUrl" alt="Preview lampiran gambar" />
      <div class="dms-actions">
        <button type="button" autofocus @click="lightboxUrl = ''">Tutup</button>
      </div>
    </Modal>

    <Toast :text="notice" @clear="notice = ''" />
  </section>
</template>

<style scoped>
.problems-page { display: grid; gap: 1rem; }
.problems-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap; }
.problems-header h1 { margin: 0; font-size: 1.5rem; }
.header-btns { display: flex; gap: .5rem; flex-wrap: wrap; }
.header-btns button { border: 1px solid var(--line); padding: .5rem .85rem; font-size: .88rem; }
.header-btns button.primary { border-color: transparent; }

.filter-bar { display: flex; flex-wrap: wrap; gap: .5rem; align-items: center; }
.search-box {
  flex: 1 1 16rem; min-width: 12rem; display: flex; align-items: center; gap: .45rem;
  padding: .42rem .65rem; border: 1px solid var(--line); border-radius: .5rem;
  background: var(--paper); color: var(--muted);
}
.search-box input { flex: 1; min-width: 0; border: 0; background: transparent; color: var(--ink); font: inherit; font-size: .88rem; outline: none; }
.filter-bar select, .filter-bar input[type=date] {
  padding: .45rem .6rem; border: 1px solid var(--line); border-radius: .5rem;
  background: var(--paper); color: var(--ink); font: inherit; font-size: .85rem;
}
.reset-btn { border: 1px solid var(--line); padding: .42rem .7rem; font-size: .84rem; }

.table-wrap { overflow-x: auto; border: 1px solid var(--line); border-radius: .75rem; background: var(--paper); }
.problems-table { width: 100%; border-collapse: collapse; font-size: .88rem; }
.problems-table th {
  text-align: left; font-size: .76rem; text-transform: uppercase; letter-spacing: .04em;
  color: var(--muted); background: var(--panel); padding: .6rem .75rem; border-bottom: 1px solid var(--line); white-space: nowrap;
}
.problems-table td { padding: .65rem .75rem; border-bottom: 1px solid var(--line); vertical-align: middle; }
.problems-table tbody tr { cursor: pointer; }
.problems-table tbody tr:last-child td { border-bottom: 0; }
.problems-table tbody tr:hover { background: var(--panel); }
.problems-table tbody tr.active { background: var(--tint); }
.col-date { font-variant-numeric: tabular-nums; white-space: nowrap; color: var(--muted); font-size: .84rem; }
.prob-title { display: block; line-height: 1.35; }
.prob-excerpt {
  display: block; max-width: 28rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  color: var(--muted); font-size: .8rem; margin-top: .15rem;
}
.cat-badge {
  display: inline-block; padding: .15rem .55rem; border-radius: 1rem; font-size: .78rem; font-weight: 600;
  background: var(--tint); color: var(--accent); white-space: nowrap;
}
.pic-chip {
  display: inline-block; padding: .15rem .45rem; border-radius: .35rem; font-size: .78rem; font-weight: 700;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  background: var(--panel); border: 1px solid var(--line); white-space: nowrap;
}
.col-steps { white-space: nowrap; color: var(--muted); font-size: .82rem; }
.img-count { display: inline-flex; align-items: center; gap: .2rem; margin-left: .45rem; color: var(--accent); }
.empty-cell { text-align: center; color: var(--muted); padding: 1.5rem; }
.muted { color: var(--muted); }

.pagination-bar {
  display: flex; justify-content: space-between; align-items: center; gap: .75rem; flex-wrap: wrap;
  font-size: .85rem; color: var(--muted);
}
.page-summary { font-variant-numeric: tabular-nums; }
.page-controls { display: flex; align-items: center; gap: .4rem; }
.page-controls select {
  padding: .35rem .55rem; border: 1px solid var(--line); border-radius: .45rem;
  background: var(--paper); color: var(--ink); font: inherit; font-size: .83rem;
}
.page-controls button {
  padding: .35rem; border: 1px solid var(--line); border-radius: .45rem;
  background: var(--paper); color: var(--ink);
}
.page-indicator { min-width: 3.5rem; text-align: center; font-variant-numeric: tabular-nums; color: var(--ink); }

.problem-detail {
  padding: 1.1rem 1.2rem; border: 1px solid var(--line); border-radius: .75rem; background: var(--paper);
  display: grid; gap: 1rem;
}
.detail-header { display: flex; justify-content: space-between; align-items: flex-start; gap: .75rem; flex-wrap: wrap; }
.detail-header h2 { margin: 0; font-size: 1.2rem; }
.detail-meta { display: flex; flex-wrap: wrap; align-items: center; gap: .5rem; margin-top: .35rem; }
.detail-actions { display: flex; gap: .4rem; }
.detail-actions button { border: 1px solid var(--line); padding: .4rem .7rem; font-size: .84rem; }
.danger-btn:hover { color: #b22c4e; border-color: #b22c4e66; }

.detail-block h3 {
  margin: 0 0 .45rem; font-size: .8rem; font-weight: 700; text-transform: uppercase;
  letter-spacing: .04em; color: var(--muted);
}
.preserve { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.5; font-size: .9rem; }
.steps-list { list-style: none; margin: 0; padding: 0; display: grid; gap: .65rem; }
.step-card {
  display: flex; align-items: flex-start; gap: .65rem; padding: .7rem .8rem;
  border: 1px solid var(--line); border-radius: .55rem; background: var(--panel);
}
.step-num {
  flex: none; width: 1.45rem; height: 1.45rem; border-radius: 50%; display: grid; place-items: center;
  background: var(--tint); color: var(--accent); font-size: .78rem; font-weight: 700;
}
.step-content { flex: 1; min-width: 0; }
.step-text-row { display: flex; align-items: flex-start; justify-content: space-between; gap: .5rem; }
.copy-btn { flex: none; padding: .28rem; color: var(--muted); }

.lightbox-dialog { width: min(56rem, 94vw); }
.lightbox-img { display: block; max-width: 100%; max-height: 75dvh; margin: auto; border-radius: .4rem; }
</style>
