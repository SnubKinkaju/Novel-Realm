import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { ReviewResponse } from '@/lib/api/schema'
import { ReviewSection } from '@/modules/reviews'
import { sessionQuery } from '@/modules/session'
import { reader, requestUrl, review, reviewPage, summaryOf } from '../../../../support/review-fixtures'
import { renderWithClient, testQueryClient } from '../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../support/stub-api'

const ALICE = reader(1, 'Alice')
const BRUNOS = review(11, reader(2, 'Bruno'), 5, 'Un chef-d’œuvre')

afterEach(() => {
  vi.unstubAllGlobals()
})

const MY_REVIEW_URL = '/api/novels/7/reviews/me'

/**
 * The API of one novel's reviews, with Alice's review kept between the requests. Without one, reading it answers 404,
 * as the API does.
 */
function reviewsApi(initial: ReviewResponse | null) {
  let mine = initial
  const all = () => (mine === null ? [BRUNOS] : [mine, BRUNOS])
  const fetchMock = stubApi({
    'GET /api/novels/7/reviews': () => reviewPage(all()),
    'GET /api/novels/7/reviews/summary': () => summaryOf(all()),
    'PUT /api/novels/7/reviews': () => {
      mine = review(10, ALICE, 4, 'Prenant')

      return mine
    },
    'DELETE /api/novels/7/reviews/me': () => {
      mine = null

      return null
    },
  })
  const answer = fetchMock.getMockImplementation()

  fetchMock.mockImplementation((input, init) => {
    const readsMine = (init?.method ?? 'GET') === 'GET' && requestUrl(input).pathname === MY_REVIEW_URL

    if (readsMine && mine !== null) return Promise.resolve(Response.json(mine))

    return answer === undefined ? Promise.reject(new Error('fetch has no stub')) : answer(input, init)
  })

  return fetchMock
}

function openSection(onReviewChanged = vi.fn()) {
  const client = testQueryClient()

  client.setQueryData(sessionQuery.queryKey, ALICE)
  renderWithClient(<ReviewSection novelId={7} onReviewChanged={onReviewChanged} />, client)

  return onReviewChanged
}

describe('ReviewSection', () => {
  it("shows the summary and the other readers' reviews", async () => {
    reviewsApi(null)
    openSection()

    expect(await screen.findByText('Un chef-d’œuvre')).toBeInTheDocument()
    expect(screen.getByText('Les autres lecteurs')).toBeInTheDocument()
    expect(screen.getByText(/1 avis/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: "Publier l'avis" })).toBeDisabled()
  })

  it('publishes a first review, then shows it as the reader’s and tells the page', async () => {
    const user = userEvent.setup()
    const fetchMock = reviewsApi(null)
    const onReviewChanged = openSection()

    await user.click(await screen.findByRole('radio', { name: '4 étoiles' }))
    await user.type(screen.getByRole('textbox', { name: 'Votre commentaire' }), '  Prenant  ')
    await user.click(screen.getByRole('button', { name: "Publier l'avis" }))

    expect(await screen.findByText('Vous')).toBeInTheDocument()
    expect(screen.getByText('Prenant')).toBeInTheDocument()
    expect(onReviewChanged).toHaveBeenCalledOnce()
    expect(writesOf(fetchMock)).toEqual([{ route: 'PUT /api/novels/7/reviews', body: { rating: 4, body: 'Prenant' } }])
  })

  it('opens the published review in the form, and cancelling keeps it as it was', async () => {
    const user = userEvent.setup()

    reviewsApi(review(10, ALICE, 3, 'Correct sans plus'))
    openSection()

    await user.click(await screen.findByRole('button', { name: /Modifier/ }))
    expect(screen.getByRole('textbox', { name: 'Votre commentaire' })).toHaveValue('Correct sans plus')
    expect(screen.getByRole('radio', { name: '3 étoiles' })).toBeChecked()

    await user.click(screen.getByRole('button', { name: 'Annuler' }))
    expect(screen.getByText('Correct sans plus')).toBeInTheDocument()
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument()
  })

  it('deletes the review and offers the empty form again', async () => {
    const user = userEvent.setup()
    const fetchMock = reviewsApi(review(10, ALICE, 3))
    const onReviewChanged = openSection()

    await user.click(await screen.findByRole('button', { name: /Supprimer/ }))

    expect(await screen.findByRole('button', { name: "Publier l'avis" })).toBeDisabled()
    await waitFor(() => {
      expect(onReviewChanged).toHaveBeenCalledOnce()
    })
    expect(writesOf(fetchMock)).toEqual([{ route: 'DELETE /api/novels/7/reviews/me', body: undefined }])
  })

  it('shows why the reviews could not be read', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(Response.json({ message: 'Service indisponible' }, { status: 503 })))
    openSection()

    expect(await screen.findByText('Impossible de charger les avis : Service indisponible')).toBeInTheDocument()
  })
})
