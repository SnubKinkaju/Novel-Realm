import { PaintBoardIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'
import { ACCENTS, schedulePreferencesSync, setAccent, useAccent } from '@/modules/preferences'
import { ACCENT_SYNC_DELAY_MS } from '../constants/appearance.constants'

/** The accent of the whole site, applied at once and copied to the account. */
export function AccentPicker() {
  const current = useAccent()

  return (
    <section className='rounded-2xl border border-border bg-card p-5 sm:p-7'>
      <h2 className='flex items-center gap-2 font-heading text-base font-bold'>
        <Icon icon={PaintBoardIcon} size={17} />
        Couleur d'accent
      </h2>
      <p className='mt-0.5 text-sm text-muted-foreground'>
        Appliquée à toute l'application (boutons, liens, jauges…) et mémorisée sur votre compte.
      </p>

      <div className='mt-4 grid grid-cols-3 gap-2 sm:grid-cols-6'>
        {ACCENTS.map((accent) => {
          const active = accent.id === current

          return (
            <button
              key={accent.id}
              type='button'
              aria-pressed={active}
              onClick={() => {
                setAccent(accent.id)
                schedulePreferencesSync(ACCENT_SYNC_DELAY_MS)
              }}
              className={cn(
                'flex flex-col items-center gap-2 rounded-xl border p-3 transition-colors',
                active ? 'border-primary ring-1 ring-primary' : 'border-border hover:border-primary/40',
              )}
            >
              <span className='size-7 rounded-full ring-1 ring-foreground/15' style={{ background: accent.primary }} />
              <span className='text-xs font-medium'>{accent.label}</span>
            </button>
          )
        })}
      </div>

      <p className='mt-4 text-xs text-muted-foreground'>
        Le thème sombre fait partie de l'identité de Novel Realm — les thèmes clairs (Clair, Sépia…) existent là où ils comptent : dans le
        lecteur.
      </p>
    </section>
  )
}
