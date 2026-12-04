/** How far the page can scroll, in pixels: zero when it fits the window. */
export function scrollableHeight(): number {
  return document.documentElement.scrollHeight - window.innerHeight
}

/** How far the reader scrolled, from 0 to 100, unrounded. */
export function scrolledPercent(): number {
  const height = scrollableHeight()

  return height > 0 ? Math.min(100, Math.max(0, (window.scrollY / height) * 100)) : 0
}
