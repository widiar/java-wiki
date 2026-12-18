import { mount, flushPromises } from '@vue/test-utils'
import { expect, it, vi } from 'vitest'
import Exporter from '../../src/modules/exporter/Exporter.vue'
import { api } from '../../src/modules/wiki/api'

vi.mock('../../src/modules/wiki/api', () => ({ api:vi.fn(), request:vi.fn(), RequestError:Error }))

it('allows guest selection and preview, and invalidates downloads after filter changes', async () => {
  vi.mocked(api).mockImplementation(async path => {
    if (path.endsWith('sources')) return [{id:'one',name:'Reports'}]
    if (path.endsWith('columns')) return [{name:'amount',type:'int4'},{name:'title',type:'text'}]
    return [['12']]
  })
  const view = mount(Exporter)
  await flushPromises()
  expect(view.text()).not.toContain('Connections')
  await view.get('.export-lookup input').setValue('orders')
  await view.get('form').trigger('submit')
  await flushPromises()
  await view.get('input[type=checkbox]').setValue(true)
  await view.get('.filter-tools button').trigger('click')
  await view.get('[aria-label="Operator 1"]').trigger('click')
  await view.findAll('[role=option]').find(o => o.text() === 'Greater than or equal to')!.trigger('click')
  await view.get('.filter-row input').setValue('10')
  await view.get('section > .export-bar .primary').trigger('click')
  await flushPromises()
  expect(api).toHaveBeenCalledWith('public/export/preview','POST',{source:'one',table:'orders',fields:['amount'],filters:[{field:'amount',operator:'GTE',value:'10'}]})
  expect(view.get('tbody').text()).toContain('12')
  expect(view.text()).toContain('Excel (.xlsx)')
  await view.get('.filter-row input').setValue('15')
  expect(view.text()).not.toContain('Excel (.xlsx)')
  view.unmount()
})

it('offers connection settings only to members and requires a password on save', async () => {
  vi.mocked(api).mockResolvedValue([])
  const view = mount(Exporter,{props:{member:true}})
  await flushPromises()
  await view.get('.export-bar button').trigger('click')
  await flushPromises()
  await view.get('button.primary').trigger('click')
  expect(view.get('input[type=password]').attributes('required')).toBeDefined()
  expect(view.text()).toContain('Admins and KLA users can download')
  const toggle = view.get('[role=switch]')
  expect(toggle.attributes('aria-checked')).toBe('false')
  expect(view.get('[role=alert]').text()).toContain('TLS is disabled')
  await toggle.trigger('click')
  expect(toggle.attributes('aria-checked')).toBe('true')
  expect(view.find('[role=alert]').exists()).toBe(false)
  view.unmount()
})

it('downloads with all selected filters using the file endpoint, without reusing preview data', async () => {
  const { request } = await import('../../src/modules/wiki/api')
  vi.mocked(api).mockImplementation(async path => {
    if (path.endsWith('sources')) return [{id:'report',name:'Reports'}]
    if (path.endsWith('columns')) return [{name:'code',type:'text'}]
    return [['0012']]
  })
  vi.mocked(request).mockResolvedValue({blob:async () => new Blob(['file'])} as Response)
  const click = vi.spyOn(HTMLAnchorElement.prototype,'click').mockImplementation(() => {})
  const original = URL.createObjectURL
  URL.createObjectURL = vi.fn(() => 'blob:test')
  const view = mount(Exporter)
  try {
    await flushPromises()
    await view.get('.export-lookup input').setValue('orders')
    await view.get('form').trigger('submit')
    await flushPromises()
    await view.get('input[type=checkbox]').setValue(true)
    await view.get('.filter-tools button').trigger('click')
    await view.get('.filter-row input').setValue('0012')
    await view.get('section > .export-bar .primary').trigger('click')
    await flushPromises()
    for (const [label,format] of [['CSV','csv'],['Excel (.xlsx)','xlsx']]) {
      await view.findAll('button').find(button => button.text() === label)!.trigger('click')
      await flushPromises()
      expect(request).toHaveBeenCalledWith('public/export/'+format,'POST',{source:'report',table:'orders',fields:['code'],filters:[{field:'code',operator:'EQUAL',value:'0012'}]})
    }
    expect(click).toHaveBeenCalledTimes(2)
  } finally {
    click.mockRestore()
    URL.createObjectURL = original
    view.unmount()
  }
})

it('opens the KLA exporter as a page and sends mixed filter joins', async () => {
  const { default: GuestReader } = await import('../../src/modules/wiki/GuestReader.vue')
  vi.mocked(api).mockImplementation(async path => {
    if (path.endsWith('sources')) return [{id:'one',name:'Reports'}]
    if (path.endsWith('columns')) return [{name:'is_playing',type:'bool'}]
    return []
  })
  history.replaceState(null,'','#database-exporter')
  const view = mount(GuestReader,{props:{account:{username:'test',name:'Test',role:'KLA',mustChange:false}}})
  try {
    await flushPromises()
    expect(view.get('details a[href="#database-exporter"]').attributes('aria-current')).toBe('page')
    expect(view.get('main h1').text()).toBe('Database Exporter')
    expect(view.find('dialog').exists()).toBe(false)
    await view.get('.export-lookup input').setValue('songs')
    await view.get('form').trigger('submit')
    await flushPromises()
    await view.get('.field-list input').setValue(true)
    for (const label of ['Add filter','OR filter','AND filter']) {
      await view.findAll('.filter-tools button').find(b=>b.text() === label)!.trigger('click')
    }
    expect(view.get('[aria-label="Join 2"]').text()).toBe('OR')
    expect(view.get('[aria-label="Join 3"]').text()).toBe('AND')
    await view.get('section > .export-bar .primary').trigger('click')
    await flushPromises()
    expect(api).toHaveBeenCalledWith('public/export/preview','POST',expect.objectContaining({
      filters:[expect.anything(),expect.objectContaining({join:'OR'}),expect.objectContaining({join:'AND'})],
    }))
    await view.get('[aria-label="Remove filter 1"]').trigger('click')
    expect(view.get('[aria-label="Join 2"]').text()).toBe('AND')
  } finally {
    view.unmount()
    history.replaceState(null,'','/')
  }
})

it('searches WHERE fields independently and preserves the selection on Escape', async () => {
  vi.mocked(api).mockImplementation(async path => path.endsWith('sources')
    ? [{id:'one',name:'Reports'}]
    : ['id','customer_name','customer_email','status'].map(name => ({name,type:'text'})))
  const view = mount(Exporter, {attachTo: document.body})
  await flushPromises()
  await view.get('.export-lookup input').setValue('orders')
  await view.get('form').trigger('submit')
  await flushPromises()
  await view.get('.filter-tools button').trigger('click')
  await view.get('.filter-tools button').trigger('click')
  await view.get('[aria-label="Filter field 2"]').trigger('click')
  const input = view.get('.select-search')
  await input.setValue('missing')
  expect(view.text()).toContain('No matching fields')
  await input.setValue('CuStOmEr')
  expect(view.findAll('[role=option]')).toHaveLength(2)
  await input.trigger('keydown',{key:'ArrowDown'})
  await input.trigger('keydown',{key:'Enter'})
  expect(view.get('[aria-label="Filter field 1"]').text()).toBe('id')
  expect(view.get('[aria-label="Filter field 2"]').text()).toBe('customer_email')
  await view.get('[aria-label="Filter field 2"]').trigger('click')
  expect(view.findAll('[role=option]')).toHaveLength(4)
  await view.get('.select-search').setValue('status')
  await view.get('.select-search').trigger('keydown',{key:'Escape'})
  expect(view.get('[aria-label="Filter field 2"]').text()).toBe('customer_email')
  view.unmount()
})

it('keeps TLS enabled for existing connections that use it', async () => {
  vi.mocked(api).mockImplementation(async path => path === 'export/connections'
    ? [{id:'saved',settings:{name:'Reports',tls:true,tables:['orders']}}] : [])
  const view = mount(Exporter,{props:{member:true}})
  await flushPromises()
  await view.get('.export-bar button').trigger('click')
  await flushPromises()
  await view.get('.source button').trigger('click')
  expect(view.get('[role=switch]').attributes('aria-checked')).toBe('true')
  view.unmount()
})
