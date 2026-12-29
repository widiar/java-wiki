import { createApp, h } from 'vue'
import Page from '../../src/modules/wiki/Page.vue'
import '../../src/modules/platform/theme.css'

const page = { id: 1, title: 'Test', author: 'test', modified: '2026-01-01T00:00:00Z', visibility: 'PRIVATE' as const,
  content: JSON.stringify({ type: 'doc', content: [{ type: 'paragraph' }] }) }
createApp({ render: () => h('div', { class: 'workspace', 'data-theme': 'dark' }, [h('main', [h(Page, { page })])]) }).mount('#app')
