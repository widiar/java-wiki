import { cpSync } from 'node:fs'
import { resolve, sep } from 'node:path'
import vue from '@vitejs/plugin-vue'
import { defineConfig, type Plugin } from 'vite'

/** Keeps Excalidraw offline: bundles its fonts and removes the CDN fallback. */
function excalidraw(): Plugin {
  let out = ''
  return {
    name: 'excalidraw-offline',
    apply: 'build',
    configResolved(config) { out = resolve(config.root, config.build.outDir) },
    transform(code, id) {
      if (id.includes('@excalidraw/excalidraw') && code.includes('`https://esm.sh/')) {
        return { code: code.replaceAll('`https://esm.sh/', '`${location.origin}/assets/excalidraw/'), map: null }
      }
    },
    writeBundle() {
      // Xiaolai (Chinese) takes 13 MB. Those characters use a system font instead.
      cpSync(resolve(import.meta.dirname, 'node_modules/@excalidraw/excalidraw/dist/prod/fonts'),
        resolve(out, 'assets/excalidraw/fonts'), { recursive: true, filter: source => !source.includes(sep + 'Xiaolai') })
    },
  }
}

export default defineConfig({
  plugins: [vue(), excalidraw()],
  server: {
    proxy: {
      '/api': { target: 'http://localhost:8080', ws: true },
      '/drawio': 'http://localhost:8080',
      '/assets/excalidraw': 'http://localhost:8080',
    },
  },
})
