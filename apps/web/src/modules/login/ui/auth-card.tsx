import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { FormError } from '@/components/form-error/ui/form-error'
import { Button } from '@/components/primitives/button'
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/primitives/card'
import { GoogleButton } from './google-button'

interface AuthCardProps {
  title: string
  description: string
  /** The fields of the form. */
  children: ReactNode
  error: string | null
  submit: { label: string; pendingLabel: string; pending: boolean; onSubmit: () => void }
  googleLabel: string
  /** The way to the other form: « Pas de compte ? Créer un compte ». */
  elsewhere: { prompt: string; label: string; to: string }
}

/** The card both forms share: fields, error, submit button, then Google and the way to the other form. */
export function AuthCard({ title, description, children, error, submit, googleLabel, elsewhere }: Readonly<AuthCardProps>) {
  return (
    <Card className='w-full'>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        <CardDescription>{description}</CardDescription>
      </CardHeader>

      <CardContent className='flex flex-col gap-4'>
        {children}
        <FormError message={error} />
      </CardContent>

      <CardFooter className='flex flex-col gap-4'>
        <Button className='w-full' onClick={submit.onSubmit} disabled={submit.pending}>
          {submit.pending ? submit.pendingLabel : submit.label}
        </Button>

        <div className='flex w-full items-center gap-3'>
          <span className='h-px flex-1 bg-border' />
          <span className='text-xs text-muted-foreground'>ou</span>
          <span className='h-px flex-1 bg-border' />
        </div>

        <GoogleButton label={googleLabel} />

        <p className='text-sm text-muted-foreground'>
          {elsewhere.prompt}{' '}
          <Link to={elsewhere.to} className='text-primary underline-offset-4 hover:underline'>
            {elsewhere.label}
          </Link>
        </p>
      </CardFooter>
    </Card>
  )
}
