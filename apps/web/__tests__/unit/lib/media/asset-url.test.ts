import { describe, expect, it } from 'vitest'
import { assetUrl } from '@/lib/media/asset-url'

describe('assetUrl', () => {
  it('serves a path of the API from the API origin', () => {
    expect(assetUrl('/uploads/avatars/a.png')).toBe('http://localhost:8080/uploads/avatars/a.png')
  })

  it('keeps an absolute address', () => {
    expect(assetUrl('https://lh3.googleusercontent.com/photo')).toBe('https://lh3.googleusercontent.com/photo')
  })
})
