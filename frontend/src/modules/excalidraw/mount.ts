import { createElement } from 'react'
import { createRoot } from 'react-dom/client'
import { Excalidraw, exportToSvg, serializeAsJSON } from '@excalidraw/excalidraw'
import type { ExcalidrawImperativeAPI } from '@excalidraw/excalidraw/types'
import '@excalidraw/excalidraw/index.css'
import { svgFile } from '../diagram/pages'

export const SCENE_LIMIT = 2097152

export type Drawing = { save: () => Promise<{ scene: string; file: File }>; unmount: () => void }

/** Mounts the React editor and resolves once it can export. */
export function mountExcalidraw(element: HTMLElement, scene: string) {
  return new Promise<Drawing>(resolve => {
    const root = createRoot(element)
    async function save(api: ExcalidrawImperativeAPI) {
      const elements = api.getSceneElements()
      if (!elements.length) throw new Error('Draw something first.')
      // Opening a file or converting Mermaid can still add images.
      if (elements.some(item => item.type === 'image')) throw new Error('Images are not supported. Remove them first.')
      const json = serializeAsJSON(elements, api.getAppState(), {}, 'local')
      if (new Blob([json]).size > SCENE_LIMIT) throw new Error('Drawing is over 2 MiB. Split it into smaller drawings.')
      const svg = await exportToSvg({
        elements, files: null,
        appState: { ...api.getAppState(), exportBackground: true, exportWithDarkMode: false, exportEmbedScene: false },
      })
      const file = svgFile(new XMLSerializer().serializeToString(svg))
      if (file.size > 5242880) throw new Error('Preview is over 5 MiB. Split it into smaller drawings.')
      return { scene: json, file }
    }
    root.render(createElement(Excalidraw, {
      initialData: scene ? JSON.parse(scene) : null,
      autoFocus: true,
      UIOptions: { tools: { image: false } },
      excalidrawAPI: api => resolve({ save: () => save(api), unmount: () => root.unmount() }),
    }))
  })
}
