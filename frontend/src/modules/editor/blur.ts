export function activateBlur(event: MouseEvent | KeyboardEvent, requestLogin?: () => void) {
  if (event instanceof KeyboardEvent && !['Enter', ' '].includes(event.key)) return
  const mark = event.target instanceof Element
    ? event.target.closest<HTMLElement>('.tiptap[contenteditable=false] [data-blur]') : null
  if (!mark) return
  if (mark.hasAttribute('data-visible') && (event.target as Element).closest('a')) return
  event.preventDefault()
  event.stopPropagation()
  if (requestLogin) return requestLogin()
  if (mark.toggleAttribute('data-visible')) mark.removeAttribute('aria-label')
  else mark.setAttribute('aria-label', 'Reveal hidden text')
}
