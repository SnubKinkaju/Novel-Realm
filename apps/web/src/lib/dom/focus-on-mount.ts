/**
 * A ref callback that focuses its element once, when it mounts: what `autoFocus` does, without the attribute that
 * jsx-a11y refuses. It must stay one stable function, or React would call it, and focus, on every render.
 */
export function focusOnMount(element: HTMLElement | null): void {
  element?.focus()
}
