import test from 'node:test'
import assert from 'node:assert/strict'
import { download } from './holidays.mjs'

test('paginates, clips multi-day events, ignores cancelled events and duplicates', async () => {
  const holiday = { summary: 'Libur', start: { date: '2026-12-31' }, end: { date: '2027-01-02' } }
  let calls = 0
  const result = await download(2026, 2027, 'test-key', async (url, options) => {
    assert.equal(options.headers['X-Goog-Api-Key'], 'test-key')
    assert.equal(url.searchParams.get('timeMax'), '2028-01-01T00:00:00+07:00')
    if (++calls === 1) return Response.json({ items: [holiday], nextPageToken: 'more' })
    assert.equal(url.searchParams.get('pageToken'), 'more')
    return Response.json({ items: [holiday, { status: 'cancelled' }, { start: { dateTime: 'skip' } }] })
  })
  assert.deepEqual(result.holidays.map(h => h.date), ['2026-12-31', '2027-01-01'])
  assert.equal(calls, 2)
  assert.ok(!JSON.stringify(result).includes('test-key'))
})

test('fails without credentials or on empty years and HTTP errors', async () => {
  await assert.rejects(download(2026, 2026, ''), /GOOGLE_API_KEY/)
  await assert.rejects(download(2026, 2026, 'test', async () => Response.json({items:[]})), /kosong/)
  await assert.rejects(download(2026, 2026, 'test', async () => new Response(null, {status:403})), /403/)
})
