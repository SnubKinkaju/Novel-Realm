import { afterEach, describe, expect, it, vi } from 'vitest'
import { applyStoredAccent, getStoredAccent, isAccentId, setAccent } from '@/modules/preferences/state/accent.storage'

const overrideStyle = () => document.getElementById('accent-vars')

afterEach(() => {
  localStorage.clear()
  overrideStyle()?.remove()
})

describe('accent storage', () => {
  it('defaults to crimson, the accent of the built stylesheet', () => {
    expect(getStoredAccent()).toBe('crimson')
    localStorage.setItem('app-accent', 'not-an-accent')
    expect(getStoredAccent()).toBe('crimson')
  })

  it('remembers an accent, overrides the tokens and tells the readers', () => {
    const listener = vi.fn()

    window.addEventListener('nr-accent-change', listener)
    setAccent('emerald')
    window.removeEventListener('nr-accent-change', listener)

    expect(getStoredAccent()).toBe('emerald')
    expect(overrideStyle()?.textContent).toContain('--primary:#10b981;')
    expect(listener).toHaveBeenCalledOnce()
  })

  it('removes the override for the default accent', () => {
    setAccent('violet')
    localStorage.setItem('app-accent', 'crimson')
    applyStoredAccent()

    expect(overrideStyle()).toBeNull()
  })

  it('recognises the accent ids only', () => {
    expect(isAccentId('amber')).toBe(true)
    expect(isAccentId('pink')).toBe(false)
    expect(isAccentId(3)).toBe(false)
  })
})
