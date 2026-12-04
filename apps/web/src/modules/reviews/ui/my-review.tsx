import { useState } from 'react'
import type { ReviewResponse } from '@/lib/api/schema'
import { MyReviewCard } from './my-review-card'
import { MyReviewEditor } from './my-review-editor'

interface MyReviewProps {
  novelId: number
  /** The reader's published review, or null. Key the component on its id, so that a first review or a deletion resets it. */
  review: ReviewResponse | null
  pseudo: string
  avatarUrl: string | null
  /** Told once a change of the review is saved and the reviews are read again. */
  onChanged: () => void
}

export function MyReview({ novelId, review, pseudo, avatarUrl, onChanged }: Readonly<MyReviewProps>) {
  const [editing, setEditing] = useState(review === null)

  if (review !== null && !editing) {
    return (
      <MyReviewCard
        novelId={novelId}
        review={review}
        pseudo={pseudo}
        avatarUrl={avatarUrl}
        onEdit={() => {
          setEditing(true)
        }}
        onDeleted={onChanged}
      />
    )
  }

  return (
    <MyReviewEditor
      novelId={novelId}
      review={review}
      pseudo={pseudo}
      avatarUrl={avatarUrl}
      onSaved={() => {
        setEditing(false)
        onChanged()
      }}
      onCancel={() => {
        setEditing(false)
      }}
    />
  )
}
