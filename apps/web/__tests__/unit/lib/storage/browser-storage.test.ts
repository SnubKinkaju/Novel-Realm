import { afterEach, describe, expect, it, vi } from 'vitest'
import { readStored, readStoredJson, removeStored, writeStored } from '@/lib/storage/browser-storage'

afterEach(() => {
  localStorage.clear()
  vi.restoreAllMocks()
})

describe('browser storage', () => {
  it('writes, reads and removes a value', () => {
    writeStored('key', 'value')
    expect(readStored('key')).toBe('value')
    removeStored('key')
    expect(readStored('key')).toBeNull()
  })

  it('reads JSON, and null for nothing, an empty string or broken JSON', () => {
    writeStored('json', '{"a":1}')
    expect(readStoredJson('json')).toEqual({ a: 1 })
    expect(readStoredJson('missing')).toBeNull()
    writeStored('empty', '')
    expect(readStoredJson('empty')).toBeNull()
    writeStored('broken', '{')
    expect(readStoredJson('broken')).toBeNull()
  })

  it('keeps going when the browser refuses the storage', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError')
    })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('full', 'QuotaExceededError')
    })
    vi.spyOn(Storage.prototype, 'removeItem').mockImplementation(() => {
      throw new DOMException('denied', 'SecurityError')
    })

    expect(readStored('key')).toBeNull()
    expect(() => {
      writeStored('key', 'value')
      removeStored('key')
    }).not.toThrow()
  })
})
