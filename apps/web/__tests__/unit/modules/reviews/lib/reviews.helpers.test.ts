import { describe, expect, it } from 'vitest'
import { REVIEW_BODY_MAX } from '@/modules/reviews/constants/reviews.constants'
import { bodyToSend, clampBody, isRated, nextPageOf, othersOf, ratingBars, wasEdited } from '@/modules/reviews/lib/reviews.helpers'
import { reader, review, reviewPage, summaryOf } from '../../../../support/review-fixtures'

const ALICE = reader(1, 'Alice')
const BRUNO = reader(2, 'Bruno')

describe('nextPageOf', () => {
  it('names the following page until the last one', () => {
    expect(nextPageOf(reviewPage([], 0, 3))).toBe(1)
    expect(nextPageOf(reviewPage([], 2, 3))).toBeUndefined()
  })
})

describe('othersOf', () => {
  it("leaves out the reader's own review", () => {
    const reviews = [review(10, ALICE, 4), review(11, BRUNO, 2)]

    expect(othersOf(reviews, ALICE.id).map(({ id }) => id)).toEqual([11])
  })

  it('keeps every review for a visitor without an account', () => {
    expect(othersOf([review(10, ALICE, 4)], undefined)).toHaveLength(1)
  })
})

describe('ratingBars', () => {
  it('lists every rating from 5 down to 1 with its share in percent', () => {
    const bars = ratingBars(summaryOf([review(1, ALICE, 5), review(2, BRUNO, 5), review(3, ALICE, 3), review(4, BRUNO, 1)]))

    expect(bars).toEqual([
      { star: 5, count: 2, share: 50 },
      { star: 4, count: 0, share: 0 },
      { star: 3, count: 1, share: 25 },
      { star: 2, count: 0, share: 0 },
      { star: 1, count: 1, share: 25 },
    ])
  })

  it('draws empty bars when nobody reviewed the novel', () => {
    expect(ratingBars({ count: 0, average: 0, distribution: {} }).every(({ share }) => share === 0)).toBe(true)
  })
})

describe('wasEdited', () => {
  it('tells an edited review from one left as published', () => {
    const published = review(1, ALICE, 4)

    expect(wasEdited(published)).toBe(false)
    expect(wasEdited({ ...published, updatedAt: '2026-03-02T10:00:00Z' })).toBe(true)
  })
})

describe('the draft of a review', () => {
  it('cuts the comment at the length the API accepts', () => {
    expect(clampBody('a'.repeat(REVIEW_BODY_MAX + 5))).toHaveLength(REVIEW_BODY_MAX)
  })

  it('sends a blank comment as none, and a comment trimmed', () => {
    expect(bodyToSend('   ')).toBeNull()
    expect(bodyToSend('  Superbe  ')).toBe('Superbe')
  })

  it('needs a rating of one star at least', () => {
    expect(isRated(0)).toBe(false)
    expect(isRated(1)).toBe(true)
  })
})
