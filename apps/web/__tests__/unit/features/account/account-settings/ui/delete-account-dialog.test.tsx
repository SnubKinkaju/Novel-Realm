import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { DeleteAccountDialog } from '@/features/account/account-settings/ui/delete-account-dialog'
import { renderWithClient } from '../../../../../support/render-with-client'
import { stubApi } from '../../../../../support/stub-api'

afterEach(() => {
  vi.unstubAllGlobals()
})

describe('DeleteAccountDialog', () => {
  it('unlocks the deletion only once the pseudo is typed', async () => {
    stubApi({})
    renderWithClient(<DeleteAccountDialog pseudo='reader' open onClose={vi.fn()} />)
    const confirm = screen.getByRole('button', { name: 'Supprimer définitivement' })

    expect(confirm).toBeDisabled()
    await userEvent.type(screen.getByLabelText(/Pour confirmer/), 'reade')
    expect(confirm).toBeDisabled()
    await userEvent.type(screen.getByLabelText(/Pour confirmer/), 'r ')

    expect(confirm).toBeEnabled()
  })

  it('shows why the deletion failed', async () => {
    stubApi({})
    renderWithClient(<DeleteAccountDialog pseudo='reader' open onClose={vi.fn()} />)

    await userEvent.type(screen.getByLabelText(/Pour confirmer/), 'reader')
    await userEvent.click(screen.getByRole('button', { name: 'Supprimer définitivement' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('No answer for DELETE /api/users/me')
  })

  it('empties the confirmation when it closes', async () => {
    const onClose = vi.fn()

    stubApi({})
    renderWithClient(<DeleteAccountDialog pseudo='reader' open onClose={onClose} />)

    await userEvent.type(screen.getByLabelText(/Pour confirmer/), 'reader')
    await userEvent.click(screen.getByRole('button', { name: 'Annuler' }))

    expect(onClose).toHaveBeenCalledOnce()
    expect(screen.getByLabelText(/Pour confirmer/)).toHaveValue('')
  })
})
