import { renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, useLocation } from 'react-router'
import { describe, expect, it } from 'vitest'
import { useArrowKeyNavigation } from '@/features/reading/reader/chrome/hooks/use-arrow-key-navigation'

function renderNavigation(enabled: boolean) {
  const wrapper = ({ children }: { children: ReactNode }) => (
    <MemoryRouter initialEntries={['/novels/7/chapters/2']}>{children}</MemoryRouter>
  )

  return renderHook(
    () => {
      useArrowKeyNavigation({ previous: '/novels/7/chapters/1', next: null, enabled })

      return useLocation().pathname
    },
    { wrapper },
  )
}

const press = (key: string, target: EventTarget = document.body) => {
  target.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true }))
}

describe('useArrowKeyNavigation', () => {
  it('opens the previous chapter with the left arrow, and nothing past the last one', async () => {
    const { result } = renderNavigation(true)

    press('ArrowRight')
    expect(result.current).toBe('/novels/7/chapters/2')
    press('ArrowLeft')

    await expect.poll(() => result.current).toBe('/novels/7/chapters/1')
  })

  it('leaves the arrows to a field being typed in', () => {
    const input = document.body.appendChild(document.createElement('input'))
    const { result } = renderNavigation(true)

    press('ArrowLeft', input)
    input.remove()

    expect(result.current).toBe('/novels/7/chapters/2')
  })

  it('leaves the arrows to an open panel', () => {
    const { result } = renderNavigation(false)

    press('ArrowLeft')

    expect(result.current).toBe('/novels/7/chapters/2')
  })
})
