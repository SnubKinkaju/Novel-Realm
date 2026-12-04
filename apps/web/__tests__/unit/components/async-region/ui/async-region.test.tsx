import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { AsyncRegion, type RegionRead } from '@/components/async-region/ui/async-region'

function renderRegion(read: RegionRead<string[]>) {
  render(
    <AsyncRegion
      read={read}
      pending={<p>pending</p>}
      failed={(error) => <p>failed: {error.message}</p>}
      isEmpty={(items) => items.length === 0}
      empty={<p>empty</p>}
    >
      {(items) => <p>{items.join(', ')}</p>}
    </AsyncRegion>,
  )
}

describe('AsyncRegion', () => {
  it('shows the pending state until the first answer', () => {
    renderRegion({ data: undefined, error: null })

    expect(screen.getByText('pending')).toBeInTheDocument()
  })

  it('shows the failure of a read that never answered', () => {
    renderRegion({ data: undefined, error: new Error('down') })

    expect(screen.getByText('failed: down')).toBeInTheDocument()
  })

  it('keeps an answer already shown when a later refresh fails', () => {
    renderRegion({ data: ['dragon'], error: new Error('down') })

    expect(screen.getByText('dragon')).toBeInTheDocument()
  })

  it('shows the empty state for an empty answer', () => {
    renderRegion({ data: [], error: null })

    expect(screen.getByText('empty')).toBeInTheDocument()
  })

  it('renders nothing for a failure it was given no way to show', () => {
    const { container } = render(
      <AsyncRegion read={{ data: undefined, error: new Error('down') }} pending={<p>pending</p>}>
        {() => <p>loaded</p>}
      </AsyncRegion>,
    )

    expect(container).toBeEmptyDOMElement()
  })
})
