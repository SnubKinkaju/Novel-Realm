import { describe, expect, it } from 'vitest'
import { focusOnMount } from '@/lib/dom/focus-on-mount'

describe('focusOnMount', () => {
  it('focuses the element it receives and ignores the null of an unmount', () => {
    const field = document.createElement('input')

    document.body.append(field)
    focusOnMount(field)
    focusOnMount(null)

    expect(document.activeElement).toBe(field)
    field.remove()
  })
})
