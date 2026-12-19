/**
 * Click/Enter/Space handler for blurred text in a read-only page: toggles reveal.
 * Guests get `requestLogin` instead, since their copy has no real text behind the blur.
 * A click on a link inside revealed text is left alone so the link still opens.
 */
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
