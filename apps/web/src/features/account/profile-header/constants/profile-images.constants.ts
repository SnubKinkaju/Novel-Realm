import type { ImageTarget } from '../types/profile-header.types'

export const ACCEPTED_IMAGE_TYPES: readonly string[] = ['image/png', 'image/jpeg', 'image/webp']

const MEGABYTE = 1024 * 1024

/** The largest file each image accepts, and how the refusal names it. */
export const IMAGE_LIMITS: Readonly<Record<ImageTarget, { maxBytes: number; label: string }>> = {
  avatar: { maxBytes: 2 * MEGABYTE, label: '2 Mo' },
  banner: { maxBytes: 4 * MEGABYTE, label: '4 Mo' },
}
