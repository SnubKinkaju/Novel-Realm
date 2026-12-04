import { useState } from 'react'
import { useNavigate } from 'react-router'
import { paths } from '@/lib/routing/paths.constants'
import { useRegister } from '../hooks/login.mutations'
import { AuthCard } from './auth-card'
import { CredentialField, SignInFields } from './credential-field'

/** Creates an account, then opens the sign-in page. */
export function RegisterForm() {
  const register = useRegister()
  const navigate = useNavigate()
  const [pseudo, setPseudo] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')

  function submit() {
    register.mutate({ pseudo, email, password }, { onSuccess: () => void navigate(paths.login) })
  }

  return (
    <AuthCard
      title='Créer un compte'
      description='Rejoins NovelRealm en quelques secondes.'
      error={register.error?.message ?? null}
      submit={{ label: 'Créer mon compte', pendingLabel: 'Création…', pending: register.isPending, onSubmit: submit }}
      googleLabel="S'inscrire avec Google"
      elsewhere={{ prompt: 'Déjà un compte ?', label: 'Se connecter', to: paths.login }}
    >
      <CredentialField id='pseudo' label='Pseudo' value={pseudo} onChange={setPseudo} />
      <SignInFields email={email} onEmail={setEmail} password={password} onPassword={setPassword} />
    </AuthCard>
  )
}
