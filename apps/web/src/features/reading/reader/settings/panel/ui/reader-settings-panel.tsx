import { Cancel01Icon, RefreshIcon } from '@hugeicons/core-free-icons'
import { useEffect } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'
import { restoreDefaultReaderPreferences } from '@/modules/preferences'
import { LayoutSettings } from './layout-settings'
import { ThemeSettings } from './theme-settings'
import { TypographySettings } from './typography-settings'

interface ReaderSettingsPanelProps {
  open: boolean
  onClose: () => void
}

/** Closes the panel on Escape while it is open. */
function useCloseOnEscape(open: boolean, onClose: () => void) {
  useEffect(() => {
    if (!open) return undefined

    const listening = new AbortController()

    document.addEventListener(
      'keydown',
      (event) => {
        if (event.key === 'Escape') onClose()
      },
      { signal: listening.signal },
    )

    return () => {
      listening.abort()
    }
  }, [open, onClose])
}

/** The reader's settings, in a panel sliding in from the right in the site's dark theme, whatever the page's theme. */
export function ReaderSettingsPanel({ open, onClose }: Readonly<ReaderSettingsPanelProps>) {
  useCloseOnEscape(open, onClose)

  return (
    <div className={cn('dark fixed inset-0 z-50', !open && 'pointer-events-none')} aria-hidden={!open}>
      <div
        role='presentation'
        onClick={onClose}
        className={cn(
          'absolute inset-0 bg-background/50 transition-opacity duration-300 motion-reduce:transition-none',
          open ? 'opacity-100' : 'opacity-0',
        )}
      />

      <aside
        role='dialog'
        aria-modal='true'
        aria-label='Réglages de lecture'
        className={cn(
          'absolute right-0 top-0 flex h-full w-[22rem] max-w-[88vw] flex-col border-l border-border bg-popover text-foreground shadow-2xl transition-transform duration-300 motion-reduce:transition-none',
          open ? 'translate-x-0' : 'translate-x-full',
        )}
      >
        <header className='flex items-center justify-between border-b border-border px-5 py-4'>
          <h2 className='font-heading text-lg font-bold'>Affichage</h2>
          <button
            type='button'
            onClick={onClose}
            aria-label='Fermer les réglages'
            className='grid size-8 place-items-center rounded-full text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground'
          >
            <Icon icon={Cancel01Icon} size={18} />
          </button>
        </header>

        <div className='flex-1 space-y-7 overflow-y-auto px-5 py-6'>
          <ThemeSettings />
          <TypographySettings />
          <LayoutSettings />
        </div>

        <footer className='border-t border-border px-5 py-4'>
          <button
            type='button'
            onClick={restoreDefaultReaderPreferences}
            className='inline-flex items-center gap-2 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground'
          >
            <Icon icon={RefreshIcon} size={16} />
            Réinitialiser les réglages
          </button>
        </footer>
      </aside>
    </div>
  )
}
