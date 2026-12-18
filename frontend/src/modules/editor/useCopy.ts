import { onBeforeUnmount, ref } from 'vue'

export function useCopy() {
  const status = ref('')
  let feedback: number | undefined
  onBeforeUnmount(() => clearTimeout(feedback))

  async function copy(value: string) {
    try {
      if (navigator.clipboard) await navigator.clipboard.writeText(value)
      else {
        // Clipboard API is unavailable on some intranet hosts.
        const input = document.createElement('textarea')
        input.style.cssText = 'position:fixed;opacity:0;pointer-events:none'
        input.value = value
        const previous = document.activeElement
        document.body.append(input)
        try {
          input.select()
          if (!document.execCommand('copy')) throw new Error()
        } finally {
          input.remove()
          if (previous instanceof HTMLElement) previous.focus()
        }
      }
      status.value = 'Copied'
    } catch { status.value = 'Copy unavailable' }
    clearTimeout(feedback)
    feedback = window.setTimeout(() => { status.value = '' }, 2000)
  }
  return { copy, status }
}
