import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { useNovelShelving } from '@/modules/shelving/hooks/use-novel-shelving'
import { category, entry, novel } from '../../../../support/library-fixtures'
import { clientWrapper, testQueryClient } from '../../../../support/render-with-client'
import { stubApi, writesOf, type StubAnswers } from '../../../../support/stub-api'

const DUNE = novel(7, 'Dune')

afterEach(() => {
  vi.unstubAllGlobals()
})

function renderShelving(answers: StubAnswers) {
  const fetchMock = stubApi(answers)
  const { result } = renderHook(() => useNovelShelving(DUNE.id), { wrapper: clientWrapper(testQueryClient()) })

  return { fetchMock, result }
}

describe('useNovelShelving', () => {
  it('tells where the novel stands in the library and on the shelves', async () => {
    const { result } = renderShelving({
      'GET /api/library': [entry(DUNE, 'PAUSED')],
      'GET /api/categories': [category(1, 'Favourites', [DUNE]), category(2, 'Classics')],
    })

    await waitFor(() => {
      expect(result.current.categories).toHaveLength(2)
    })
    expect(result.current.inLibrary).toBe(true)
    expect(result.current.status).toBe('PAUSED')
    expect(result.current.shelvedIn).toEqual(new Set([1]))
  })

  it('reads the library and the shelves again after dropping the novel, which leaves its shelves too', async () => {
    let library = [entry(DUNE, 'READING')]
    let shelves = [category(1, 'Favourites', [DUNE])]
    const { fetchMock, result } = renderShelving({
      'GET /api/library': () => library,
      'GET /api/categories': () => shelves,
      'DELETE /api/library/7': () => {
        library = []
        shelves = [category(1, 'Favourites')]

        return null
      },
    })

    await waitFor(() => {
      expect(result.current.inLibrary).toBe(true)
    })
    act(() => {
      result.current.toggleLibrary(false)
    })

    await waitFor(() => {
      expect(result.current.shelvedIn.size).toBe(0)
    })
    expect(result.current.inLibrary).toBe(false)
    expect(writesOf(fetchMock)).toEqual([{ route: 'DELETE /api/library/7', body: undefined }])
  })

  it('creates a shelf holding the novel and reports it once the shelves are read again', async () => {
    let shelves = [category(1, 'Favourites')]
    const created = vi.fn()
    const { result } = renderShelving({
      'GET /api/library': [entry(DUNE, 'READING')],
      'GET /api/categories': () => shelves,
      'POST /api/categories': category(5, 'To reread'),
      'POST /api/categories/5/novels': () => {
        shelves = [...shelves, category(5, 'To reread', [DUNE])]

        return shelves[1]
      },
    })

    await waitFor(() => {
      expect(result.current.inLibrary).toBe(true)
    })
    act(() => {
      result.current.createCategory('To reread', created)
    })

    await waitFor(() => {
      expect(created).toHaveBeenCalledOnce()
    })
    expect(result.current.shelvedIn).toEqual(new Set([5]))
  })
})
