<script setup lang="ts">
import { ImagePlus, X } from '@lucide/vue'

defineProps<{
  images: string[]
  resolveUrl: (id: string) => string
  editable?: boolean
  disabled?: boolean
}>()

const emit = defineEmits<{
  add: [files: File[]]
  remove: [index: number]
  preview: [url: string]
}>()

function onPick(event: Event) {
  const input = event.target as HTMLInputElement
  const picked = Array.from(input.files ?? [])
  input.value = ''
  if (picked.length) emit('add', picked)
}
</script>

<template>
  <div v-if="images.length || editable" class="image-strip">
    <div v-for="(id, idx) in images" :key="id + '-' + idx" class="image-thumb">
      <button type="button" class="thumb-open" @click="emit('preview', resolveUrl(id))" aria-label="Perbesar gambar">
        <img :src="resolveUrl(id)" alt="Lampiran gambar" loading="lazy" />
      </button>
      <button v-if="editable" type="button" class="thumb-remove" :disabled="disabled"
        aria-label="Hapus gambar" title="Hapus gambar" @click="emit('remove', idx)">
        <X :size="13" aria-hidden="true" />
      </button>
    </div>

    <label v-if="editable" class="pick-image" :class="{ disabled }">
      <ImagePlus :size="15" aria-hidden="true" />
      <span>Pilih gambar</span>
      <input type="file" accept="image/png,image/jpeg,image/webp" multiple :disabled="disabled" @change="onPick" />
    </label>
    <small v-if="editable" class="paste-hint">atau Ctrl+V di kolom teks</small>
  </div>
</template>

<style scoped>
.image-strip { display: flex; flex-wrap: wrap; align-items: center; gap: .55rem; margin-top: .45rem; }
.image-thumb {
  position: relative; border: 1px solid var(--line); border-radius: .45rem;
  background: var(--panel); overflow: hidden;
}
.workspace .thumb-open { display: block; padding: 0; border-radius: 0; }
.thumb-open img { display: block; width: 4.75rem; height: 3.5rem; object-fit: cover; }
.workspace .thumb-remove {
  position: absolute; top: 2px; right: 2px; padding: 2px; border-radius: 50%;
  background: #101825c9; color: #fff;
}
.workspace .thumb-remove:hover { background: #b22c4e; color: #fff; }
.pick-image {
  display: inline-flex; align-items: center; gap: .35rem; padding: .35rem .65rem;
  border: 1px dashed var(--line); border-radius: .45rem; font-size: .8rem;
  color: var(--muted); cursor: pointer;
}
.pick-image:hover { border-color: var(--accent); color: var(--accent); background: var(--tint); }
.pick-image.disabled { opacity: .5; pointer-events: none; }
.pick-image input { display: none; }
.paste-hint { font-size: .76rem; color: var(--muted); }
</style>
