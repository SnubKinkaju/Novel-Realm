import { useNavigate } from 'react-router'
import { paths } from '@/lib/routing/paths.constants'
import { useSignOut } from '@/modules/session'

/** Signs out, then opens the sign-in page. */
export function useSignOutAndLeave(): () => void {
  const signOut = useSignOut()
  const navigate = useNavigate()

  return () => {
    signOut.mutate(undefined, { onSuccess: () => void navigate(paths.login) })
  }
}
