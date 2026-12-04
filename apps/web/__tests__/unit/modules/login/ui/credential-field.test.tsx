import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { SignInFields } from '@/modules/login/ui/credential-field'

describe('SignInFields', () => {
  it('shows the email and the password and reports what is typed in each', async () => {
    const user = userEvent.setup()
    const onEmail = vi.fn()
    const onPassword = vi.fn()

    render(<SignInFields email='lu@novel.fr' onEmail={onEmail} password='' onPassword={onPassword} />)
    await user.type(screen.getByLabelText('Mot de passe'), 'x')
    await user.type(screen.getByLabelText('Email'), 'y')

    expect(screen.getByLabelText('Email')).toHaveValue('lu@novel.fr')
    expect(screen.getByLabelText('Mot de passe')).toHaveAttribute('type', 'password')
    expect(onPassword).toHaveBeenCalledWith('x')
    expect(onEmail).toHaveBeenCalledWith('lu@novel.fry')
  })
})
