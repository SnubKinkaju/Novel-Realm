import { useState } from 'react'
import { imageRejection } from '../lib/image-file.helpers'
import type { ImageChange, ImageTarget } from '../types/profile-header.types'
import { useProfileImageChange } from './profile-images.mutations'

export interface ProfileImages {
  /** The image being sent, or null. */
  busy: ImageTarget | null
  /** Why the last change was refused or failed, shown to the reader. */
  problem: string | null
  /** Sends the file picked for an image, once it passes the format and size checks. */
  pick: (target: ImageTarget, file: File | undefined) => void
  remove: (target: ImageTarget) => void
}

/** The avatar and banner changes of the profile header, which share one busy state and one message. */
export function useProfileImages(): ProfileImages {
  const change = useProfileImageChange()
  const [rejection, setRejection] = useState<string | null>(null)

  function send(next: ImageChange) {
    setRejection(null)
    change.mutate(next)
  }

  return {
    busy: change.isPending ? change.variables.target : null,
    problem: rejection ?? change.error?.message ?? null,
    pick: (target, file) => {
      if (file === undefined) return

      const refused = imageRejection(file, target)

      if (refused === null) send({ target, file })
      else setRejection(refused)
    },
    remove: (target) => {
      send({ target, file: null })
    },
  }
}
