import { useState } from 'react'
import { useNavigate } from 'react-router'
import { paths } from '@/lib/routing/paths.constants'
import { useSignIn } from '@/modules/session'
import { AuthCard } from './auth-card'
import { SignInFields } from './credential-field'

/** Signs in with an email and a password, then opens the library. */
export function LoginForm() {
  const signIn = useSignIn()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')

  function submit() {
    signIn.mutate({ email, password }, { onSuccess: () => void navigate(paths.library) })
  }

  return (
    <AuthCard
      title='Connexion'
      description='Accède à ton compte NovelRealm.'
      error={signIn.error?.message ?? null}
      submit={{ label: 'Se connecter', pendingLabel: 'Connexion…', pending: signIn.isPending, onSubmit: submit }}
      googleLabel='Se connecter avec Google'
      elsewhere={{ prompt: 'Pas de compte ?', label: 'Créer un compte', to: paths.register }}
    >
      <SignInFields email={email} onEmail={setEmail} password={password} onPassword={setPassword} />
    </AuthCard>
  )
}
