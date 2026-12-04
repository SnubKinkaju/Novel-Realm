import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { StarRating } from '@/components/star-rating/ui/star-rating'

describe('StarRating', () => {
  it('reads the rating out to one decimal', () => {
    render(<StarRating value={3.46} />)

    expect(screen.getByRole('img', { name: '3.5 sur 5' })).toBeInTheDocument()
  })
})
