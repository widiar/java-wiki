<script setup lang="ts">
import { computed, ref } from 'vue'
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { Server, Pencil, Trash2, KeyRound, ChevronDown, Link2 } from '@lucide/vue'
import { fields, shared, type Credential, type InfrastructureData } from './infrastructure'
import InfrastructureDialog from './InfrastructureDialog.vue'
import Field from './InfrastructureField.vue'

const props = defineProps(nodeViewProps)
const options = props.extension.options
const data = computed(() => props.node.attrs as InfrastructureData)
const editing = computed(() => !options.publicOnly && options.editing?.())
const dialog = ref(false)
const collapsed = ref<string[]>([])
const cards = computed(() => data.value.servers.map(server => ({
  server, accounts: data.value.accounts.filter(a => !shared(a) && a.ids.includes(server.id)),
})))
function value(account: Credential, key: typeof fields[number], id: string) {
  const common = key === 'username' ? account.usernameShared : account.passwordShared
  return account[key]?.[common ? 'all' : id]
}
function toggle(id: string) {
  collapsed.value = collapsed.value.includes(id) ? collapsed.value.filter(v => v !== id) : [...collapsed.value, id]
}
</script>
<template>
  <NodeViewWrapper class="infra" contenteditable="false">
    <div class="infra-top">
      <strong>{{ data.title }}</strong>
      <template v-if="editing">
        <button type="button" aria-label="Edit infrastructure" @click="dialog = true"><Pencil :size="16" />Edit</button>
        <button type="button" aria-label="Remove infrastructure" @click="deleteNode()"><Trash2 :size="16" /></button>
      </template>
    </div>
    <div v-for="(account, i) in data.accounts.filter(shared)" :key="i" class="shared box">
      <div class="line"><KeyRound :size="18" /><b>{{ account.label }}</b><small>Shared credentials</small></div>
      <small>{{ data.servers.filter(s => account.ids.includes(s.id)).map(s => s.env + ' · ' + s.host).join(' / ') }}</small>
      <div class="fields">
        <Field v-for="key in fields" :key="key" :label="key === 'username' ? 'Username' : 'Password'" secret
          :restricted="options.publicOnly" :value="account[key]?.all" />
      </div>
    </div>
    <div class="servers">
      <div v-for="{ server, accounts } in cards" :key="server.id" class="box">
        <div class="line head"><Server :size="18" /><Field heading label="Hostname" :value="server.host" /><span :data-env="server.env.toUpperCase()">{{ server.env }}</span></div>
        <div v-if="server.ip || server.port || server.database || server.notes" class="spec">
          <Field v-if="server.ip" label="IP address" :value="server.ip" />
          <Field v-if="server.port" label="Port" :value="server.port" />
          <Field v-if="server.database" label="Database" :value="server.database" />
          <small v-if="server.notes">{{ server.notes }}</small>
        </div>
        <button v-if="accounts.length" type="button" class="toggle" :aria-expanded="!collapsed.includes(server.id)" @click="toggle(server.id)">
          <KeyRound :size="15" />Credentials ({{ accounts.length }})<ChevronDown :size="15" />
        </button>
        <template v-if="!collapsed.includes(server.id)">
          <div v-for="(account,i) in accounts" :key="i" class="account">
            <b>{{ account.label }}</b>
            <Field v-for="key in fields" :key="key" :label="key === 'username' ? 'Username' : 'Password'" secret
              :restricted="options.publicOnly" :value="value(account, key, server.id)" />
            <small v-if="account.ids.length > 1 && (account.usernameShared || account.passwordShared)">
              <Link2 :size="13" /> Shared {{ account.usernameShared ? 'username' : 'password' }}
            </small>
          </div>
        </template>
      </div>
    </div>
    <InfrastructureDialog v-if="dialog && editing" :initial="data" @cancel="dialog = false" @save="updateAttributes($event); dialog = false" />
  </NodeViewWrapper>
</template>
<style scoped>
.infra { margin:1rem 0; color:var(--ink); container-type:inline-size; line-height:1.45; overflow-wrap:anywhere; }
.infra-top,.line { display:flex; align-items:center; gap:.55rem; }
.infra-top { margin-bottom:.75rem; }
.infra-top strong { font-size:1.25rem; flex:1; }
.line b { flex:1; min-width:0; }
.line svg,.account b { color:var(--accent); }
.box { border:1px solid var(--line); border-radius:.8rem; background:var(--paper); min-width:0; }
.shared { padding:1rem; margin-bottom:.8rem; background:color-mix(in srgb,var(--paper) 94%,#16a387); border-color:color-mix(in srgb,var(--line) 65%,#16a387); }
.infra small { color:var(--muted); white-space:pre-wrap; }
.servers,.fields { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:1rem; align-items:start; }
.fields { margin-top:.5rem; border-top:1px solid var(--line); }
.head,.spec,.account { padding:.75rem 1rem; }
.head,.account { border-top:1px solid var(--line); }
.head { border-top:0; border-bottom:1px solid var(--line); }
[data-env] { padding:.15rem .5rem; font-size:.75rem; font-weight:700; background:var(--tint); color:var(--accent); border-radius:.4rem; }
[data-env=UAT] { background:#fff0d5; color:#914500; }
[data-env=PROD] { background:#ffe0e0; color:#942225; }
.workspace .toggle { width:100%; padding:.65rem 1rem; border-radius:0; background:var(--panel); font-size:.86rem; font-weight:600; color:var(--ink); }
.toggle svg:last-child { margin-left:auto; }
.toggle[aria-expanded=false] svg:last-child { transform:rotate(-90deg); }
.account { font-size:.9rem; }
@container (min-width: 990px) { .servers { grid-template-columns:repeat(3,minmax(0,1fr)); } }
@container (max-width: 620px) { .servers,.fields { grid-template-columns:minmax(0,1fr); } .fields {gap:0} }
</style>
