import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useRef } from 'react'
import { describe, expect, it, vi } from 'vitest'
import { useDismiss } from '@/hooks/use-dismiss'

function Popover({ open, close }: Readonly<{ open: boolean; close: () => void }>) {
  const container = useRef<HTMLDivElement>(null)

  useDismiss(container, open, close)

  return (
    <>
      <div ref={container}>
        <button type='button'>Inside</button>
      </div>
      <button type='button'>Outside</button>
    </>
  )
}

describe('useDismiss', () => {
  it('closes on a press outside and on Escape, never on a press inside', async () => {
    const user = userEvent.setup()
    const close = vi.fn()

    render(<Popover open close={close} />)
    await user.click(screen.getByRole('button', { name: 'Inside' }))
    expect(close).not.toHaveBeenCalled()

    await user.click(screen.getByRole('button', { name: 'Outside' }))
    await user.keyboard('{Escape}')
    expect(close).toHaveBeenCalledTimes(2)
  })

  it('listens to nothing while closed', async () => {
    const user = userEvent.setup()
    const close = vi.fn()

    render(<Popover open={false} close={close} />)
    await user.click(screen.getByRole('button', { name: 'Outside' }))
    await user.keyboard('{Escape}')

    expect(close).not.toHaveBeenCalled()
  })
})
