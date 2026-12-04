import { Input } from '@/components/primitives/input'
import { Label } from '@/components/primitives/label'

interface CredentialFieldProps {
  id: string
  label: string
  type?: 'email' | 'password'
  placeholder?: string
  value: string
  onChange: (value: string) => void
}

/** One labelled field of the sign-in or sign-up form. */
export function CredentialField({ id, label, type, placeholder, value, onChange }: Readonly<CredentialFieldProps>) {
  return (
    <div className='flex flex-col gap-2'>
      <Label htmlFor={id}>{label}</Label>
      <Input
        id={id}
        type={type}
        placeholder={placeholder}
        value={value}
        onChange={(event) => {
          onChange(event.target.value)
        }}
      />
    </div>
  )
}

interface SignInFieldsProps {
  email: string
  onEmail: (email: string) => void
  password: string
  onPassword: (password: string) => void
}

/** The email and password fields both the sign-in and the sign-up form end with. */
export function SignInFields({ email, onEmail, password, onPassword }: Readonly<SignInFieldsProps>) {
  return (
    <>
      <CredentialField id='email' label='Email' type='email' placeholder='ton@email.com' value={email} onChange={onEmail} />
      <CredentialField id='password' label='Mot de passe' type='password' value={password} onChange={onPassword} />
    </>
  )
}
