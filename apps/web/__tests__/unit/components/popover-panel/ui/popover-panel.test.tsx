import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { PopoverPanel } from '@/components/popover-panel/ui/popover-panel'

describe('PopoverPanel', () => {
  it('presents its content as a menu with the class it is given', () => {
    render(
      <PopoverPanel className='absolute right-0'>
        <button type='button'>Trier</button>
      </PopoverPanel>,
    )

    const menu = screen.getByRole('menu')

    expect(menu).toHaveClass('absolute', 'right-0')
    expect(screen.getByRole('button', { name: 'Trier' })).toBeInTheDocument()
  })
})
