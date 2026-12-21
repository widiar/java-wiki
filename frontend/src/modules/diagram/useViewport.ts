import { ref, onBeforeUnmount, onMounted } from 'vue'

type Point = { x: number; y: number }
const clamp = (value: number, limit: number) => Math.max(-limit, Math.min(limit, value))

export function useViewport() {
  const stage = ref<HTMLElement>()
  const image = ref<HTMLImageElement>()
  const scale = ref(1)
  const x = ref(0)
  const y = ref(0)
  const pointers = new Map<number, Point>()
  let observer: ResizeObserver | undefined

  function move(left: number, top: number) {
    if (!stage.value || !image.value) return
    const limit = (size: number, area: number) => Math.max(0, (size * scale.value - area) / 2)
    x.value = clamp(left, limit(image.value.clientWidth, stage.value.clientWidth))
    y.value = clamp(top, limit(image.value.clientHeight, stage.value.clientHeight))
  }
  function reset() {
    pointers.clear()
    scale.value = 1
    x.value = y.value = 0
  }
  function zoom(factor: number, from = { x: 0, y: 0 }, to = from) {
    const previous = scale.value
    scale.value = Math.min(16, Math.max(1, previous * factor))
    const ratio = scale.value / previous
    move(to.x - (from.x - x.value) * ratio, to.y - (from.y - y.value) * ratio)
  }
  function point(event: MouseEvent) {
    const rect = stage.value!.getBoundingClientRect()
    return { x: event.clientX - rect.left - rect.width / 2, y: event.clientY - rect.top - rect.height / 2 }
  }
  function wheel(event: WheelEvent) {
    if (!event.ctrlKey && !event.metaKey) return
    event.preventDefault()
    zoom(Math.exp(-event.deltaY * (event.deltaMode ? 0.05 : 0.003)), point(event))
  }
  function down(event: PointerEvent) {
    if (event.button !== 0 || pointers.size >= 2) return
    stage.value!.setPointerCapture(event.pointerId)
    pointers.set(event.pointerId, point(event))
  }
  function gesture() {
    const [a, b = a] = [...pointers.values()]
    return { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2, distance: Math.hypot(a.x - b.x, a.y - b.y) }
  }
  function drag(event: PointerEvent) {
    if (!pointers.has(event.pointerId)) return
    const before = gesture()
    pointers.set(event.pointerId, point(event))
    const after = gesture()
    zoom(before.distance ? after.distance / before.distance : 1, before, after)
  }
  function up(event: PointerEvent) { pointers.delete(event.pointerId) }
  function key(event: KeyboardEvent) {
    if (event.ctrlKey || event.metaKey || event.altKey) return
    switch (event.key) {
      case '+': case '=': zoom(1.25); break
      case '-': zoom(0.8); break
      case '0': reset(); break
      case 'ArrowLeft': move(x.value + 48, y.value); break
      case 'ArrowRight': move(x.value - 48, y.value); break
      case 'ArrowUp': move(x.value, y.value + 48); break
      case 'ArrowDown': move(x.value, y.value - 48); break
      default: return
    }
    event.preventDefault()
    event.stopPropagation()
  }
  onMounted(() => {
    if (typeof ResizeObserver !== 'undefined') {
      observer = new ResizeObserver(() => move(x.value, y.value))
      observer.observe(stage.value!)
    }
  })
  onBeforeUnmount(() => observer?.disconnect())
  return { stage, image, scale, x, y, reset, zoom, wheel, down, drag, up, key }
}
