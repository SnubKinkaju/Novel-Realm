import { act, renderHook } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { useChapterSelection } from '@/features/catalog/chapter-list/hooks/use-chapter-selection'

const SHOWN = [10, 20, 30, 40]

describe('useChapterSelection', () => {
  it('toggles one chapter in and out of the selection', () => {
    const { result } = renderHook(() => useChapterSelection(SHOWN))

    act(() => {
      result.current.toggle(20)
    })
    expect([...result.current.selected]).toEqual([20])

    act(() => {
      result.current.toggle(20)
    })
    expect(result.current.selected.size).toBe(0)
  })

  it('selects a chapter and every one shown after it', () => {
    const { result } = renderHook(() => useChapterSelection(SHOWN))

    act(() => {
      result.current.toggle(10)
    })
    act(() => {
      result.current.selectFrom(2)
    })

    expect([...result.current.selected].sort()).toEqual([10, 30, 40])
  })

  it('selects every chapter shown, then none', () => {
    const { result } = renderHook(() => useChapterSelection(SHOWN))

    act(() => {
      result.current.toggleAll()
    })
    expect(result.current.allSelected).toBe(true)

    act(() => {
      result.current.toggleAll()
    })
    expect(result.current.selected.size).toBe(0)
  })

  it('forgets the selection when the mode is left', () => {
    const { result } = renderHook(() => useChapterSelection(SHOWN))

    act(() => {
      result.current.enter()
      result.current.toggle(10)
    })
    expect(result.current.active).toBe(true)

    act(() => {
      result.current.exit()
    })

    expect(result.current.active).toBe(false)
    expect(result.current.selected.size).toBe(0)
  })
})
