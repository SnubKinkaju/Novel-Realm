import type { RefObject } from 'react'
import { ACCEPTED_IMAGE_TYPES } from '../constants/profile-images.constants'

interface ImageFileInputProps {
  inputRef: RefObject<HTMLInputElement | null>
  onPick: (file: File | undefined) => void
}

/** The hidden file input a button opens. It empties itself after each pick, so that picking the same file again sends it again. */
export function ImageFileInput({ inputRef, onPick }: Readonly<ImageFileInputProps>) {
  return (
    <input
      ref={inputRef}
      type='file'
      accept={ACCEPTED_IMAGE_TYPES.join(',')}
      className='hidden'
      onChange={(event) => {
        onPick(event.target.files?.[0])
        event.target.value = ''
      }}
    />
  )
}
