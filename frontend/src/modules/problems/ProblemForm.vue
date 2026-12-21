<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ArrowDown, ArrowUp, Plus, Trash2 } from '@lucide/vue'
import Modal from '../../shared/Modal.vue'
import { api, message } from '../wiki/api'
import { dateKey } from '../calendar/calendar'
import ImageStrip from './ImageStrip.vue'
import {
  clipboardImageFiles,
  draftProblemFiles,
  type ProblemItem,
  type ProblemStep,
  type SaveProblem,
} from './problems'

const props = defineProps<{ initial?: ProblemItem; categories: string[] }>()
const emit = defineEmits<{
  close: []
  saved: [item: ProblemItem]
  dirty: [value: boolean]
  preview: [url: string]
}>()

const drafts = draftProblemFiles()
onBeforeUnmount(() => {
  drafts.clear()
  emit('dirty', false)
})

const date = ref(props.initial?.date ?? dateKey(new Date()))
const title = ref(props.initial?.title ?? '')
const category = ref(props.initial?.category ?? '')
const pic = ref(props.initial?.pic ?? '')
const explanation = ref(props.initial?.explanation ?? '')
const explanationImages = ref<string[]>(props.initial ? [...props.initial.explanationImages] : [])
const steps = ref<ProblemStep[]>(
  props.initial
    ? props.initial.steps.map(step => ({ text: step.text, images: [...step.images] }))
    : [{ text: '', images: [] }],
)

const busy = ref(false)
const error = ref('')
const dirty = ref(false)
function markDirty() {
  if (!dirty.value) {
    dirty.value = true
    emit('dirty', true)
  }
}
watch([date, title, category, pic, explanation, explanationImages, steps], markDirty, { deep: true })

const canSubmit = computed(() => !busy.value && !!date.value && !!title.value.trim())

function appendFiles(target: string[], files: File[]) {
  error.value = ''
  for (const file of files) {
    if (target.length >= 10) {
      error.value = 'Maksimal 10 gambar per bagian.'
      break
    }
    try {
      target.push(drafts.add(file))
      markDirty()
    } catch (e) {
      error.value = e instanceof Error ? e.message : 'Gambar tidak valid.'
    }
  }
}

function onPaste(event: ClipboardEvent, target: string[]) {
  const files = clipboardImageFiles(event)
  if (!files.length) return
  event.preventDefault()
  appendFiles(target, files)
}

function addStep() {
  steps.value.push({ text: '', images: [] })
  markDirty()
}
function removeStep(index: number) {
  steps.value.splice(index, 1)
  markDirty()
}
function moveStep(index: number, delta: number) {
  const next = index + delta
  if (next < 0 || next >= steps.value.length) return
  const [item] = steps.value.splice(index, 1)
  steps.value.splice(next, 0, item)
  markDirty()
}

async function submit() {
  if (!canSubmit.value) return
  error.value = ''
  const nonEmptySteps = steps.value
    .map(step => ({ text: step.text, images: [...step.images] }))
    .filter(step => step.text.trim() !== '' || step.images.length > 0)
  const payload: SaveProblem = {
    date: date.value,
    title: title.value.trim(),
    category: category.value.trim(),
    explanation: explanation.value,
    explanationImages: [...explanationImages.value],
    pic: pic.value.trim(),
    steps: nonEmptySteps,
  }
  busy.value = true
  try {
    const formData = drafts.prepare(payload)
    const saved = props.initial
      ? await api<ProblemItem>('problems/' + props.initial.id, 'PUT', formData)
      : await api<ProblemItem>('problems', 'POST', formData)
    emit('dirty', false)
    emit('saved', saved)
  } catch (e) {
    error.value = message(e)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <Modal class="problem-dialog" :title="initial ? 'Edit Problem' : 'Tambah Problem'" :busy="busy" @cancel="emit('close')">
    <form class="problem-form" @submit.prevent="submit">
      <div class="field-row">
        <label>Tanggal
          <input v-model="date" type="date" required :disabled="busy" />
        </label>
        <label>Category
          <input v-model="category" type="text" list="problem-category-list" maxlength="120"
            placeholder="Ketik atau pilih..." :disabled="busy" />
          <datalist id="problem-category-list">
            <option v-for="cat in categories" :key="cat" :value="cat" />
          </datalist>
        </label>
        <label>PIC
          <input v-model="pic" type="text" maxlength="120" placeholder="mis. IGN" :disabled="busy" />
        </label>
      </div>

      <label>Problem
        <input v-model="title" type="text" required maxlength="500" autofocus
          placeholder="Ringkasan error / kendala" :disabled="busy" />
      </label>

      <div class="section-box">
        <label>Penjelasan Problem
          <textarea v-model="explanation" rows="3" maxlength="50000" :disabled="busy"
            placeholder="Jelaskan kronologi atau dampak. Bisa Ctrl+V screenshot langsung di sini."
            @paste="onPaste($event, explanationImages)"></textarea>
        </label>
        <ImageStrip :images="explanationImages" :resolve-url="drafts.url" editable :disabled="busy"
          @add="appendFiles(explanationImages, $event)"
          @remove="explanationImages.splice($event, 1); markDirty()"
          @preview="emit('preview', $event)" />
      </div>

      <div class="steps-section">
        <div class="steps-head">
          <strong>Solving Steps ({{ steps.length }})</strong>
          <button type="button" class="btn-step" :disabled="busy || steps.length >= 100" @click="addStep">
            <Plus :size="15" aria-hidden="true" />Tambah Step
          </button>
        </div>

        <div v-for="(step, idx) in steps" :key="idx" class="step-editor">
          <div class="step-editor-top">
            <span class="step-badge">Step {{ idx + 1 }}</span>
            <div class="step-actions">
              <button type="button" :disabled="busy || idx === 0" aria-label="Pindah step ke atas" @click="moveStep(idx, -1)">
                <ArrowUp :size="14" aria-hidden="true" />
              </button>
              <button type="button" :disabled="busy || idx === steps.length - 1" aria-label="Pindah step ke bawah" @click="moveStep(idx, 1)">
                <ArrowDown :size="14" aria-hidden="true" />
              </button>
              <button type="button" :disabled="busy" aria-label="Hapus step" @click="removeStep(idx)">
                <Trash2 :size="14" aria-hidden="true" />
              </button>
            </div>
          </div>
          <textarea v-model="step.text" rows="2" maxlength="20000" :disabled="busy"
            placeholder="Langkah pengecekan/solusi atau potongan log. Bisa Ctrl+V gambar."
            @paste="onPaste($event, step.images)"></textarea>
          <ImageStrip :images="step.images" :resolve-url="drafts.url" editable :disabled="busy"
            @add="appendFiles(step.images, $event)"
            @remove="step.images.splice($event, 1); markDirty()"
            @preview="emit('preview', $event)" />
        </div>
        <p v-if="!steps.length" class="hint">Belum ada langkah solving. Klik "Tambah Step" bila perlu.</p>
      </div>

      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy" @click="emit('close')">Batal</button>
        <button type="submit" class="primary" :disabled="!canSubmit">
          {{ busy ? 'Menyimpan…' : 'Simpan' }}
        </button>
      </div>
    </form>
  </Modal>
</template>

<style scoped>
.problem-dialog { width: min(48rem, 95vw); max-height: 92dvh; overflow-y: auto; }
.problem-form { display: grid; gap: .8rem; }
.problem-form label { display: block; font-size: .88rem; min-width: 0; }
.problem-form textarea {
  display: block; width: 100%; box-sizing: border-box; margin-top: .35rem; padding: .55rem .65rem;
  font: inherit; font-size: .9rem; line-height: 1.45; border-radius: .45rem;
  border: 1px solid var(--line); background: var(--paper); color: var(--ink); resize: vertical;
}
.field-row { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: .65rem; }
.section-box, .step-editor {
  padding: .75rem; border: 1px solid var(--line); border-radius: .6rem; background: var(--panel);
}
.steps-section { display: grid; gap: .6rem; }
.steps-head { display: flex; align-items: center; justify-content: space-between; gap: .5rem; }
.btn-step { border: 1px dashed var(--line); padding: .35rem .7rem; font-size: .85rem; }
.step-editor-top { display: flex; align-items: center; justify-content: space-between; gap: .5rem; margin-bottom: .35rem; }
.step-badge {
  font-size: .78rem; font-weight: 700; padding: .15rem .5rem; border-radius: 1rem;
  background: var(--tint); color: var(--accent);
}
.step-actions { display: flex; gap: .2rem; }
.step-actions button { padding: .28rem; }
.hint { margin: 0; font-size: .85rem; color: var(--muted); }
@media (max-width: 40rem) {
  .field-row { grid-template-columns: 1fr; }
}
</style>
