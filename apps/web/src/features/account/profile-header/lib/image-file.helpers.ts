import { ACCEPTED_IMAGE_TYPES, IMAGE_LIMITS } from '../constants/profile-images.constants'
import type { ImageTarget } from '../types/profile-header.types'

/** Why a picked file cannot become the avatar or the banner, or null when it can. */
export function imageRejection(file: File, target: ImageTarget): string | null {
  if (!ACCEPTED_IMAGE_TYPES.includes(file.type)) return 'Format non pris en charge (JPG, PNG ou WebP)'

  const limit = IMAGE_LIMITS[target]

  return file.size > limit.maxBytes ? `Fichier trop volumineux (max ${limit.label})` : null
}
