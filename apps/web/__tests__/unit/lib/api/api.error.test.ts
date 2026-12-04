import { describe, expect, it } from 'vitest'
import { ApiError, parseApiError } from '@/lib/api/api.error'

describe('parseApiError', () => {
  it('keeps the message and the field errors of a validation answer', () => {
    const error = parseApiError(400, { status: 400, message: 'Requête invalide', errors: { pseudo: 'Trop court' }, timestamp: 'x' })

    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(400)
    expect(error.message).toBe('Requête invalide')
    expect(error.fieldErrors).toEqual({ pseudo: 'Trop court' })
  })

  it('falls back to the generic message when the body is not the contract', () => {
    expect(parseApiError(500, 'Internal Server Error').message).toBe('Erreur réseau')
    expect(parseApiError(500, { message: 42 }).message).toBe('Erreur réseau')
    expect(parseApiError(500, {}).fieldErrors).toEqual({})
  })
})
