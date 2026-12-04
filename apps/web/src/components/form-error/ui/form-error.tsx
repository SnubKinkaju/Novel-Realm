interface FormErrorProps {
  message: string | null
}

/** The error of a form, announced to assistive technologies; nothing when there is none. */
export function FormError({ message }: Readonly<FormErrorProps>) {
  if (message === null || message === '') return null

  return (
    <p role='alert' className='rounded-md border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive'>
      {message}
    </p>
  )
}
