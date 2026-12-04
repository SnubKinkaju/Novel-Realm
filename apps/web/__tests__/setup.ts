import '@testing-library/jest-dom/vitest'
import { notifyManager } from '@tanstack/react-query'
import { beforeEach, vi } from 'vitest'

// React's act waits one setImmediate, and TanStack Query notifies through setTimeout(0): under load the timer comes
// second and a state read right after act is stale. A microtask always lands inside act.
notifyManager.setScheduler(queueMicrotask)

// Browser APIs jsdom lacks. They are stubbed before every test because the tests restore their own stubs with
// vi.unstubAllGlobals, which would remove these too.
class InertIntersectionObserver {
  observe = vi.fn()
  unobserve = vi.fn()
  disconnect = vi.fn()
  takeRecords = vi.fn(() => [])
}

function inertMediaQuery(query: string) {
  return {
    matches: false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn(() => true),
  }
}

beforeEach(() => {
  vi.stubGlobal('matchMedia', inertMediaQuery)
  vi.stubGlobal('scrollTo', vi.fn())
  // Motion reveals blocks as they scroll into view through this observer.
  vi.stubGlobal('IntersectionObserver', InertIntersectionObserver)
})
