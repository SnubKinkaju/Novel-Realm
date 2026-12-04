/** The longest comment of a review, as the API validates it. */
export const REVIEW_BODY_MAX = 2000

/** A draft whose rating is not chosen yet: the API takes 1 to 5. */
export const NO_RATING = 0

export const REVIEW_PAGE_SIZE = 10

export const RATING_LABELS: Readonly<Record<number, string>> = {
  5: "Chef-d'œuvre",
  4: 'Excellent',
  3: 'Correct',
  2: 'Mitigé',
  1: 'Décevant',
}
