<script setup lang="ts">
import Modal from './Modal.vue'
defineEmits<{ stay: []; discard: [] }>()
</script>
<template>
  <Modal title="Unsaved changes" @cancel="$emit('stay')">
    <p>Leaving will discard your unsaved changes.</p>
    <div class="dms-actions">
      <button autofocus @click="$emit('stay')">Stay</button>
      <button class="primary" @click="$emit('discard')">Discard changes</button>
    </div>
  </Modal>
</template>
