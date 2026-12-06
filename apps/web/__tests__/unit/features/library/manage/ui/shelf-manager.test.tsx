import { fireEvent, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ShelfManager } from '@/features/library/manage'
import { shelfRow, shelfSummary } from '../../../../../support/library-fixtures'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi, writesOf } from '../../../../../support/stub-api'

function nthButton(name: string, index: number): HTMLElement {
  const button = screen.getAllByRole('button', { name }).at(index)

  if (!button) throw new Error(`No button ${name} at ${String(index)}`)

  return button
}

afterEach(() => vi.unstubAllGlobals())
describe('the shelf manager', () => {
  it('moves a shelf with the keyboard using the current account order', async () => {
    const summary = shelfSummary([shelfRow(4, 'Alpha'), shelfRow(6, 'Beta')])
    const fetchMock = stubApi({ 'PUT /api/categories/order': summary })

    renderWithClient(<ShelfManager summary={summary} onClose={vi.fn()} onCreate={vi.fn()} onRename={vi.fn()} onDelete={vi.fn()} />)
    expect(screen.getByRole('button', { name: 'Monter Alpha' })).toBeDisabled()
    const move = screen.getByRole('button', { name: 'Monter Beta' })

    move.focus()
    await userEvent.keyboard('{Enter}')
    await waitFor(() => {
      expect(writesOf(fetchMock)).toEqual([
        { route: 'PUT /api/categories/order', body: { categoryIds: [6, 4], expectedShelfVersion: 'shelves' } },
      ])
    })
  })

  it('moves a dragged shelf to the place it is dropped on', async () => {
    const summary = shelfSummary([shelfRow(4, 'Alpha'), shelfRow(6, 'Beta')])
    const fetchMock = stubApi({ 'PUT /api/categories/order': summary })

    renderWithClient(<ShelfManager summary={summary} onClose={vi.fn()} onCreate={vi.fn()} onRename={vi.fn()} onDelete={vi.fn()} />)
    const beta = screen.getByRole('button', { name: /^Beta/ })
    const alpha = screen.getByRole('button', { name: /^Alpha/ })

    fireEvent.dragStart(beta)
    fireEvent.dragOver(alpha)
    fireEvent.drop(alpha)
    fireEvent.dragEnd(beta)
    await waitFor(() => {
      expect(writesOf(fetchMock)).toEqual([
        { route: 'PUT /api/categories/order', body: { categoryIds: [6, 4], expectedShelfVersion: 'shelves' } },
      ])
    })
  })

  it('moves a shelf down and hands renaming and deletion to the page', async () => {
    const summary = shelfSummary([shelfRow(4, 'Alpha'), shelfRow(6, 'Beta')])
    const fetchMock = stubApi({ 'PUT /api/categories/order': summary })
    const onRename = vi.fn()
    const onDelete = vi.fn()

    renderWithClient(<ShelfManager summary={summary} onClose={vi.fn()} onCreate={vi.fn()} onRename={onRename} onDelete={onDelete} />)
    expect(screen.getByRole('button', { name: 'Descendre Beta' })).toBeDisabled()
    await userEvent.click(nthButton('Renommer', 0))
    await userEvent.click(nthButton('Supprimer', 1))
    expect(onRename).toHaveBeenCalledWith(summary.categories[0])
    expect(onDelete).toHaveBeenCalledWith(summary.categories[1])

    await userEvent.click(screen.getByRole('button', { name: 'Descendre Alpha' }))
    await waitFor(() => {
      expect(writesOf(fetchMock)).toEqual([
        { route: 'PUT /api/categories/order', body: { categoryIds: [6, 4], expectedShelfVersion: 'shelves' } },
      ])
    })
  })
})
