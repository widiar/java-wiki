import { describe, expect, it } from 'vitest'
import { connectionPath, join, openSsh, parent, size, takePending } from '../../src/modules/webssh/ssh'

describe('webssh helpers', () => {
  it('walks remote paths', () => {
    expect(parent('/var/www/app')).toBe('/var/www')
    expect(parent('/var')).toBe('/')
    expect(parent('/')).toBe('/')
    expect(join('/', 'etc')).toBe('/etc')
    expect(join('/var/www', 'app')).toBe('/var/www/app')
  })
  it('formats sizes and encodes paths', () => {
    expect(size(640)).toBe('640 B')
    expect(size(1229)).toBe('1.2 KB')
    expect(size(48 * 1024 * 1024)).toBe('48 MB')
    expect(connectionPath('c1', 'files', '/a b')).toBe('ssh/connections/c1/files?path=%2Fa%20b')
    expect(connectionPath('c1', 'mkdir')).toBe('ssh/connections/c1/mkdir')
  })
  it('hands infrastructure credentials over once, outside the URL', () => {
    openSsh({ host: '10.0.0.12', port: 22, username: 'wi', password: 'secret', label: 'web-01' })
    expect(location.hash).toBe('#ssh')
    expect(takePending()).toMatchObject({ host: '10.0.0.12', password: 'secret' })
    expect(takePending()).toBeUndefined()
  })
})

describe('copyName', () => {
  it('keeps free names and numbers copies before the extension', async () => {
    const { copyName } = await import('../../src/modules/webssh/ssh')
    expect(copyName('app.jar', ['deploy.sh'])).toBe('app.jar')
    expect(copyName('app.jar', ['app.jar'])).toBe('app copy.jar')
    expect(copyName('app.jar', ['app.jar', 'app copy.jar'])).toBe('app copy 2.jar')
    expect(copyName('.env', ['.env'])).toBe('.env copy')
    expect(copyName('releases', ['releases'])).toBe('releases copy')
  })
})

describe('editor file format', () => {
  const bytes = (s: string) => new TextEncoder().encode(s)
  it('rejects binary and invalid UTF-8', async () => {
    const { decodeText } = await import('../../src/modules/webssh/editor')
    expect(decodeText(new Uint8Array([0x50, 0x4b, 0x03, 0x04, 0x00]))).toBeUndefined()
    expect(decodeText(new Uint8Array([0x61, 0xff, 0x62]))).toBeUndefined()
  })
  it('round-trips BOM, CRLF and the final newline byte for byte', async () => {
    const { decodeText, encodeText } = await import('../../src/modules/webssh/editor')
    const { EditorState } = await import('@codemirror/state')
    for (const source of ['\uFEFFA=1\r\nB=2\r\n', 'a\nb', 'a\nb\n', '']) {
      const file = decodeText(bytes(source))!
      const state = EditorState.create({ doc: file.text, extensions: file.crlf ? [EditorState.lineSeparator.of('\r\n')] : [] })
      const out = new Uint8Array(await encodeText(state.sliceDoc(), file.bom).arrayBuffer())
      expect([...out]).toEqual([...bytes(source)])
    }
  })
  it('picks a highlighter by file name', async () => {
    const { syntax } = await import('../../src/modules/webssh/editor')
    expect((await syntax('deploy.sh'))?.name).toBe('shell')
    expect((await syntax('application.yaml'))?.name).toBe('yaml')
    expect(await syntax('.env.production')).toBeDefined()
    expect(await syntax('app.jar')).toBeUndefined()
  })
})
