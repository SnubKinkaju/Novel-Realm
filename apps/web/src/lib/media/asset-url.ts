import { API_ORIGIN } from '@/lib/config/api.constants'

/**
 * The address of a file the API serves, such as `/uploads/avatars/x.png`. An absolute address, such as a Google photo,
 * is returned as it is.
 */
export function assetUrl(path: string): string {
  return path.startsWith('http') ? path : API_ORIGIN + path
}
