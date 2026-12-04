import type { IconSvgElement } from '@hugeicons/react'

export type ImageTarget = 'avatar' | 'banner'

/** A change of one of the profile's images: a new file, or null to remove the current one. */
export interface ImageChange {
  target: ImageTarget
  file: File | null
}

/** A tile of the statistics strip. */
export interface StatTile {
  icon: IconSvgElement
  label: string
  value: string
  /** The hover text, for the tile that has more to say. */
  title?: string
}
