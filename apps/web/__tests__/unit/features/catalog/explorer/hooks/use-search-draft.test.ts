import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { SEARCH_DEBOUNCE_MS } from '@/features/catalog/explorer/constants/explorer.constants'
import { useSearchDraft } from '@/features/catalog/explorer/hooks/use-search-draft'

beforeEach(() => {
  vi.useFakeTimers()
})

afterEach(() => {
  vi.useRealTimers()
})

function renderDraft(term: string) {
  const commit = vi.fn<(term: string) => void>()
  const view = renderHook(({ current }) => useSearchDraft(current, commit), { initialProps: { current: term } })

  return { commit, view }
}

describe('useSearchDraft', () => {
  it('commits the trimmed text once typing pauses, and not before', () => {
    const { commit, view } = renderDraft('')

    act(() => {
      view.result.current[1]('  dragon ')
    })
    act(() => {
      vi.advanceTimersByTime(SEARCH_DEBOUNCE_MS - 1)
    })
    expect(commit).not.toHaveBeenCalled()
    act(() => {
      vi.advanceTimersByTime(1)
    })

    expect(commit).toHaveBeenCalledExactlyOnceWith('dragon')
    expect(view.result.current[0]).toBe('  dragon ')
  })

  it('commits only the last text of a burst of keystrokes', () => {
    const { commit, view } = renderDraft('')

    act(() => {
      view.result.current[1]('dra')
    })
    act(() => {
      vi.advanceTimersByTime(SEARCH_DEBOUNCE_MS / 2)
    })
    act(() => {
      view.result.current[1]('dragon')
    })
    act(() => {
      vi.advanceTimersByTime(SEARCH_DEBOUNCE_MS)
    })

    expect(commit).toHaveBeenCalledExactlyOnceWith('dragon')
  })

  it('takes a term changed from elsewhere and commits nothing back', () => {
    const { commit, view } = renderDraft('dragon')

    view.rerender({ current: 'sword' })
    act(() => {
      vi.advanceTimersByTime(SEARCH_DEBOUNCE_MS)
    })

    expect(view.result.current[0]).toBe('sword')
    expect(commit).not.toHaveBeenCalled()
  })

  it('keeps its spacing when the committed term comes back', () => {
    const { view } = renderDraft('')

    act(() => {
      view.result.current[1]('dragon ')
    })
    view.rerender({ current: 'dragon' })

    expect(view.result.current[0]).toBe('dragon ')
  })
})
