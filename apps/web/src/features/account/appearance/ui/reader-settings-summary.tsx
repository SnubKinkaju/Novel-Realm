import { BookOpen01Icon, RefreshIcon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Button } from '@/components/primitives/button'
import { resetReaderPreferences, useReaderPreferences } from '@/modules/preferences'
import { readerSummaryOf } from '../lib/reader-summary.helpers'

/** The reader's settings, which the reader itself changes, listed here with a way back to the defaults. */
export function ReaderSettingsSummary() {
  const { preferences, customized } = useReaderPreferences()

  return (
    <section className='rounded-2xl border border-border bg-card p-5 sm:p-7'>
      <h2 className='flex items-center gap-2 font-heading text-base font-bold'>
        <Icon icon={BookOpen01Icon} size={17} />
        Réglages de lecture
      </h2>
      <p className='mt-0.5 text-sm text-muted-foreground'>
        Modifiables pendant la lecture (bouton ⚙️ du lecteur) et synchronisés avec votre compte — vous les retrouvez sur tous vos appareils.
      </p>

      <dl className='mt-4 flex flex-wrap gap-2'>
        {readerSummaryOf(preferences).map((setting) => (
          <div
            key={setting.label}
            className='inline-flex items-baseline gap-1.5 rounded-full border border-border bg-secondary/40 px-3 py-1.5'
          >
            <dt className='text-[11px] font-medium uppercase tracking-wide text-muted-foreground'>{setting.label}</dt>
            <dd className='text-xs font-semibold'>{setting.value}</dd>
          </div>
        ))}
      </dl>

      <div className='mt-4'>
        <Button variant='outline' size='sm' disabled={!customized} onClick={resetReaderPreferences}>
          <Icon icon={RefreshIcon} size={15} />
          Réinitialiser les réglages de lecture
        </Button>
        {!customized && <p className='mt-2 text-xs text-muted-foreground'>Vous utilisez les réglages par défaut.</p>}
      </div>
    </section>
  )
}
