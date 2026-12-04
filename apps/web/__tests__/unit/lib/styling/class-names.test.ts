import { describe, expect, it } from 'vitest'
import { cn } from '@/lib/styling/class-names'

describe('cn', () => {
  it('drops falsy classes and lets a later utility win', () => {
    expect(cn('px-2 text-sm', false, undefined, 'px-4')).toBe('text-sm px-4')
  })
})
