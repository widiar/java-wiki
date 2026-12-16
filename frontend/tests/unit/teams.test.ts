import { expect, it } from 'vitest'
import { teamsUrl } from '../../src/modules/teams-link/teams'

it('menerima tautan Microsoft saja dan menjaga parameter asli', () => {
  const url = 'https://internal.sharepoint.com/:x:/t/a?x=1&v=2#t'
  expect(teamsUrl(url)).toBe(url)
  expect(teamsUrl('https://teams.microsoft.com/l/file/1')).toBeTruthy()
  for (const invalid of ['https://a.sharepoint.com.fake.net/', 'http://teams.microsoft.com/', 'javascript:x',
    'https://user@teams.microsoft.com/a', 'https://fakesharepoint.com']) expect(teamsUrl(invalid)).toBeNull()
})

import { mount } from '@vue/test-utils'
import TeamsDialog from '../../src/modules/teams-link/TeamsDialog.vue'
it('shows a clear English validation error without changing the draft', () => {
  const view = mount(TeamsDialog, { props: { initial: { url: 'https://invalid.test', label: 'Label' } } })
  expect(view.get('[role=alert]').text()).toContain('Use an HTTPS')
  expect(view.get('button[type=submit]').attributes('disabled')).toBeDefined()
  view.unmount()
})
