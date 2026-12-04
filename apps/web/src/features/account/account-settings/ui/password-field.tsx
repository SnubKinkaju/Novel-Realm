import { ViewIcon, ViewOffIcon } from '@hugeicons/core-free-icons'
import { useState } from 'react'
import { Icon } from '@/components/icon/ui/icon'

interface PasswordFieldProps {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  autoComplete: string
  error?: string | null
}

/** A password input with a button that shows or hides what is typed. */
export function PasswordField({ id, label, value, onChange, autoComplete, error = null }: Readonly<PasswordFieldProps>) {
  const [visible, setVisible] = useState(false)

  return (
    <div className='space-y-1.5'>
      <label htmlFor={id} className='text-sm font-medium'>
        {label}
      </label>
      <div className='relative'>
        <input
          id={id}
          type={visible ? 'text' : 'password'}
          value={value}
          onChange={(event) => {
            onChange(event.target.value)
          }}
          autoComplete={autoComplete}
          aria-invalid={error !== null}
          className='h-10 w-full rounded-md border border-border bg-input/30 px-3 pr-10 text-sm outline-none transition-colors focus:border-ring/60 aria-[invalid=true]:border-destructive'
        />
        <button
          type='button'
          onClick={() => {
            setVisible((shown) => !shown)
          }}
          aria-label={visible ? 'Masquer le mot de passe' : 'Afficher le mot de passe'}
          className='absolute right-1.5 top-1/2 grid size-7 -translate-y-1/2 place-items-center rounded text-muted-foreground transition-colors hover:text-foreground'
        >
          <Icon icon={visible ? ViewOffIcon : ViewIcon} size={16} />
        </button>
      </div>
      {error !== null && <p className='text-xs text-destructive'>{error}</p>}
    </div>
  )
}
