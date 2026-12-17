<script setup lang="ts">
import { ref } from 'vue'
import Modal from '../../shared/Modal.vue'
import { groupKeys, type Groups } from './calendar'
const props = defineProps<{ initial: Groups; busy: boolean; error: string }>()
const emit = defineEmits<{ close: []; save: [groups: Groups] }>()
const draft = ref(groupKeys.map(key => props.initial[key].join('\n')))
function save() {
  const groups: Groups = {a:[],b:[],c:[],d:[]}
  groupKeys.forEach((key,i) => { groups[key] = draft.value[i].split('\n').map(n => n.trim()).filter(Boolean) })
  emit('save',groups)
}
</script>
<template>
  <Modal class="calendar-dialog" title="WFH groups" :busy="busy" @cancel="emit('close')">
    <form @submit.prevent="save">
      <p>Enter one name per line. Guests can see these names on all WFH dates, including past dates.</p>
      <div class="date-pair">
        <label v-for="(key,i) in groupKeys" :key="key">Group {{ key.toUpperCase() }}
          <textarea v-model="draft[i]" rows="5" :disabled="busy"></textarea>
        </label>
      </div>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="dms-actions">
        <button type="button" :disabled="busy" @click="emit('close')">Cancel</button>
        <button class="primary" :disabled="busy">Save groups</button>
      </div>
    </form>
  </Modal>
</template>
