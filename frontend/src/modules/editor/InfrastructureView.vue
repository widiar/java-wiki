<script setup lang="ts">
import { computed, ref } from 'vue'
import { NodeViewWrapper, nodeViewProps } from '@tiptap/vue-3'
import { Pencil, Trash2, KeyRound, ChevronDown, Link2, Info, Terminal } from '@lucide/vue'
import { openSsh } from '../webssh/ssh'
import { infrastructureIcons, fields, type Credential, type InfrastructureData, type ServerData } from './infrastructure'
import InfrastructureDialog from './InfrastructureDialog.vue'
import Field from './InfrastructureField.vue'
import InfrastructureIps from './InfrastructureIps.vue'

const usernameOnly = ['username'] as const
const props = defineProps(nodeViewProps)
const options = props.extension.options
const data = computed(() => props.node.attrs as InfrastructureData)
const editing = computed(() => !options.publicOnly && options.editing?.())
const dialog = ref(false)
const expanded = ref(false)
/** An account with the same username and password on several servers is shown once, above the server cards. */
function shared(account: Credential) {
  return account.ids.length > 1 && account.usernameShared && (account.passwordShared || account.noPassword)
}
const sharedAccounts = computed(() => data.value.accounts.filter(shared).map(account => ({
  account, servers: data.value.servers.filter(server => account.ids.includes(server.id)),
})))
const cards = computed(() => data.value.servers.map(server => ({
  server, accounts: data.value.accounts.filter(a => !shared(a) && a.ids.includes(server.id)),
})))
const collapsed = ref(new Set<string>())
function toggle(id: string) {
  if (!collapsed.value.delete(id)) collapsed.value.add(id)
}
/** The username/password for `id` (or the shared value); nothing in the guest reader. */
function value(account: Credential, key: typeof fields[number], id: string) {
  if (options.publicOnly || (key === 'password' && account.noPassword)) return
  const common = key === 'username' ? account.usernameShared : account.passwordShared
  return account[key]?.[common ? 'all' : id]
}
/**
 * Ad-hoc WebSSH target for a server, or undefined. Needs SSH enabled on the card, port 22,
 * both credentials, and a plain host name or IP.
 */
function ssh(server: ServerData, account: Credential) {
  if (data.value.showSsh === false) return
  const username = value(account, 'username', server.id)
  const password = value(account, 'password', server.id)
  const host = server.ip || server.host
  if (server.port === '22' && username && password && /^[\w][\w.:-]*$/.test(host)) {
    return { host, port: 22, username, password, label: server.host }
  }
}
</script>
<template>
  <NodeViewWrapper class="infra" contenteditable="false">
    <div class="infra-top">
      <button type="button" class="section-toggle" :aria-expanded="expanded" @click="expanded = !expanded">
        <span class="symbol"><component :is="infrastructureIcons[data.icon ?? 'Server']" :size="19" /></span>
        <strong>{{ data.title }}</strong>
        <small v-if="data.servers.every(s => s.port === '22')">SSH</small>
        <ChevronDown :size="16" />
      </button>
      <template v-if="editing">
        <button type="button" aria-label="Edit infrastructure" @click="dialog = true"><Pencil :size="16" />Edit</button>
        <button type="button" aria-label="Remove infrastructure" @click="deleteNode()"><Trash2 :size="16" /></button>
      </template>
    </div>
    <div v-if="expanded" class="servers">
      <div v-if="sharedAccounts.length" class="shared-grid">
        <div v-for="({ account, servers }, i) in sharedAccounts" :key="'shared-'+i" class="shared box">
          <div class="account-heading">
            <b><KeyRound :size="16" />{{ account.label }}</b>
            <small>Shared credentials</small>
          </div>
          <small>{{ servers.map(s => s.env + ' · ' + s.host).join(' / ') }}</small>
          <div class="fields">
            <Field v-for="key in account.noPassword ? usernameOnly : fields" :key="key" :label="key === 'username' ? 'Username' : 'Password'" secret
              :restricted="options.publicOnly" :value="value(account,key,'all')" />
            <small v-if="account.noPassword">Password: None</small>
          </div>
          <div class="commands">
            <template v-for="server in servers" :key="server.id">
              <button v-if="ssh(server, account)" type="button" class="open-ssh" @click="openSsh(ssh(server, account)!)">
                <Terminal :size="15" />Open SSH · {{ server.env }} · {{ server.host }}
              </button>
            </template>
          </div>
        </div>
      </div>
      <div v-for="{ server, accounts } in cards" :key="server.id" class="box">
        <div class="spec">
          <div class="head">
            <Field heading label="Hostname" :value="server.host" />
            <span :data-env="server.env.toUpperCase()">{{ server.env.toUpperCase() }}</span>
          </div>
          <InfrastructureIps v-if="server.ip" :ip="server.ip" />
          <Field v-if="server.dns" label="DNS" :value="server.dns" />
          <Field v-if="server.port" label="Port" :value="server.port" />
          <Field v-for="(field,i) in server.customFields" :key="i" :label="field.label" :value="field.value" />
          <div v-if="server.notes.trim()" class="note"><Info :size="15" /><span>{{ server.notes }}</span></div>
        </div>
        <button v-if="accounts.length" type="button" class="access" :aria-expanded="!collapsed.has(server.id)" @click="toggle(server.id)">
          <KeyRound :size="15" />Credentials ({{ accounts.length }})<ChevronDown :size="15" />
        </button>
        <template v-if="!collapsed.has(server.id)">
          <div v-for="(account,i) in accounts" :key="i" class="account">
            <div class="account-heading">
              <b>{{ account.label }}</b>
              <small v-if="account.ids.length > 1 && (account.usernameShared || account.passwordShared)">
                <Link2 :size="13" /> Shared {{ account.usernameShared ? 'username' : 'password' }}
              </small>
            </div>
            <div class="fields">
              <Field v-for="key in account.noPassword ? usernameOnly : fields" :key="key" :label="key === 'username' ? 'Username' : 'Password'" secret
                :restricted="options.publicOnly" :value="value(account, key, server.id)" />
              <small v-if="account.noPassword">Password: None</small>
            </div>
            <button v-if="ssh(server, account)" type="button" class="open-ssh" @click="openSsh(ssh(server, account)!)">
              <Terminal :size="15" />Open SSH
            </button>
          </div>
        </template>
        <div v-if="server.active" class="server-status">Active</div>
      </div>
    </div>
    <InfrastructureDialog v-if="dialog && editing" :initial="data" @cancel="dialog = false" @save="updateAttributes($event); dialog = false" />
  </NodeViewWrapper>
</template>
<style scoped>
.infra { margin:1rem 0; color:var(--ink); background:var(--paper); border:1px solid var(--line); border-radius:.8rem; container-type:inline-size; line-height:1.45; overflow-wrap:anywhere; }
.infra-top,.head,.account-heading { display:flex; align-items:center; justify-content:space-between; gap:.5rem; }
.infra-top { padding:0 1rem; }
.workspace .section-toggle { flex:1; min-width:0; gap:.7rem; text-align:left; padding:.92rem 0; color:var(--ink); background:transparent; }
.section-toggle strong { flex:1; min-width:0; font-size:1rem; }
.section-toggle[aria-expanded=false] > svg { transform:rotate(-90deg); }
.symbol { display:grid; place-items:center; flex:none; width:34px; height:34px; border-radius:.6rem; color:var(--accent); background:var(--tint); }
.infra small,.section-toggle > svg { color:var(--muted); font-size:.75rem; }
.servers { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:.75rem; padding:0 1rem 1rem; }
.box { display:flex; flex-direction:column; border:1px solid var(--line); border-radius:.65rem; min-width:0; container-type:inline-size; }
.shared-grid { grid-column:1/-1; display:grid; gap:.75rem; grid-template-columns:repeat(auto-fit,minmax(min(100%,max(13rem,calc((100% - 1.5rem)/3))),1fr)); }
.shared { padding:1rem; background:color-mix(in srgb,var(--paper) 93%,#16a387); border-color:color-mix(in srgb,var(--line) 65%,#16a387); }
.shared .fields { margin-top:.6rem; padding-top:.5rem; border-top:1px solid var(--line); }
.commands,.account-heading b { display:flex; gap:.4rem; align-items:center; flex-wrap:wrap; }
.commands { column-gap:1rem; }
.workspace .open-ssh { display:flex; gap:.2rem; align-items:center; color:var(--accent); padding:.35rem 0; font-size:.76rem; font-weight:600; }
.spec,.account { padding:.75rem; }
.head { min-height:2rem; margin-bottom:.4rem; padding-bottom:.45rem; border-bottom:1px solid var(--line); }
[data-env] { padding:.18rem .5rem; font-size:.7rem; letter-spacing:.03em; font-weight:700; background:var(--tint); color:var(--accent); border-radius:.4rem; }
[data-env=UAT] { background:#fff0d5; color:#914500; }
[data-env=PROD] { background:#ffe0e0; color:#942225; }
.workspace .access { padding:.65rem .75rem; gap:.4rem; font-size:.8rem; font-weight:600; border-top:1px solid var(--line); border-radius:0; color:var(--accent); }
.access svg:last-child { margin-left:auto; }
.access[aria-expanded=false] svg:last-child { transform:rotate(-90deg); }
.account { border-top:1px solid var(--line); background:var(--panel); }
.account { font-size:.81rem; }
.account-heading { flex-wrap:wrap; margin-bottom:.4rem; }
.account-heading small { display:flex; align-items:center; gap:.25rem; }
.fields { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:.75rem; }
.note { display:flex; gap:.4rem; align-items:flex-start; margin-top:.45rem; white-space:pre-wrap; font-size:.8rem; color:var(--muted); }
.note svg { flex:none; margin-top:.1rem; }
.server-status { display:flex; align-items:center; gap:.45rem; margin-top:auto; padding:.55rem .75rem; border-top:1px solid var(--line); border-radius:0 0 .65rem .65rem; color:var(--muted); font-size:.77rem; font-weight:600; }
.server-status::before { content:''; width:.48rem; height:.48rem; border-radius:50%; background:currentColor; }
.account:last-child { border-radius:0 0 .65rem .65rem; }
.server-status { background:color-mix(in srgb,var(--paper) 84%,#22c55e); color:color-mix(in srgb,var(--ink) 50%,#069648); border-color:color-mix(in srgb,var(--line) 60%,#22c55e); }
@container (max-width: 620px) { .servers { grid-template-columns:minmax(0,1fr); } }
@container (max-width: 340px) { .fields { grid-template-columns:minmax(0,1fr); } }
</style>
