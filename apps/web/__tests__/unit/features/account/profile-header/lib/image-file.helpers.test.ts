import { describe, expect, it } from 'vitest'
import { imageRejection } from '@/features/account/profile-header/lib/image-file.helpers'

function fileOf(type: string, megabytes: number): File {
  const file = new File(['x'], 'picked', { type })

  Object.defineProperty(file, 'size', { value: megabytes * 1024 * 1024 })

  return file
}

describe('imageRejection', () => {
  it('accepts a PNG, a JPEG or a WebP within the limit', () => {
    expect(imageRejection(fileOf('image/png', 1), 'avatar')).toBeNull()
    expect(imageRejection(fileOf('image/jpeg', 2), 'avatar')).toBeNull()
    expect(imageRejection(fileOf('image/webp', 4), 'banner')).toBeNull()
  })

  it('refuses another format', () => {
    expect(imageRejection(fileOf('image/gif', 1), 'avatar')).toBe('Format non pris en charge (JPG, PNG ou WebP)')
  })

  it('refuses a file over the limit of its image, which the banner raises', () => {
    expect(imageRejection(fileOf('image/png', 3), 'avatar')).toBe('Fichier trop volumineux (max 2 Mo)')
    expect(imageRejection(fileOf('image/png', 3), 'banner')).toBeNull()
    expect(imageRejection(fileOf('image/png', 5), 'banner')).toBe('Fichier trop volumineux (max 4 Mo)')
  })
})
