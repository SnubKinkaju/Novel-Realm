import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { StarInput } from '@/components/star-rating/ui/star-input'

describe('StarInput', () => {
  it('marks the chosen rating and reports the star clicked', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()

    render(<StarInput value={2} onChange={onChange} disabled={false} />)
    await user.click(screen.getByRole('radio', { name: '5 étoiles' }))

    expect(screen.getByRole('radio', { name: '2 étoiles' })).toBeChecked()
    expect(screen.getByRole('radio', { name: '1 étoile' })).not.toBeChecked()
    expect(onChange).toHaveBeenCalledWith(5)
  })

  it('refuses a rating while disabled', async () => {
    const user = userEvent.setup()
    const onChange = vi.fn()

    render(<StarInput value={0} onChange={onChange} disabled />)
    await user.click(screen.getByRole('radio', { name: '3 étoiles' }))

    expect(onChange).not.toHaveBeenCalled()
  })
})
