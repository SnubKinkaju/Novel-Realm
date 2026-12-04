import { PaintBoardIcon } from '@hugeicons/core-free-icons'
import { cn } from '@/lib/styling/class-names'
import { READER_THEME_IDS, READER_THEMES, selectReaderTheme, updateReaderPreference, useReaderPreferences } from '@/modules/preferences'
import { ColorField } from '../../controls/ui/color-field'
import { SettingsSection } from '../../controls/ui/settings-section'

/** The page's theme, and the text and background colours the reader may pick over it. */
export function ThemeSettings() {
  const { preferences, foreground, background } = useReaderPreferences()
  const customColours = preferences.fg !== null || preferences.bg !== null

  return (
    <SettingsSection icon={PaintBoardIcon} title='Thème'>
      <div className='grid grid-cols-2 gap-2'>
        {READER_THEME_IDS.map((id) => {
          const theme = READER_THEMES[id]
          const active = preferences.themeId === id && !customColours

          return (
            <button
              key={id}
              type='button'
              onClick={() => {
                selectReaderTheme(id)
              }}
              aria-pressed={active}
              className={cn(
                'flex items-center gap-2 rounded-lg border p-2 transition-colors',
                active ? 'border-primary ring-1 ring-primary' : 'border-border hover:border-primary/40',
              )}
            >
              <span
                className='grid size-8 shrink-0 place-items-center rounded-md text-sm font-semibold ring-1 ring-foreground/10'
                style={{ background: theme.bg, color: theme.fg }}
              >
                Aa
              </span>
              <span className='text-sm'>{theme.label}</span>
            </button>
          )
        })}
      </div>

      <div className='grid grid-cols-2 gap-2'>
        <ColorField
          label='Texte'
          value={foreground}
          onChange={(colour) => {
            updateReaderPreference('fg', colour)
          }}
        />
        <ColorField
          label='Fond'
          value={background}
          onChange={(colour) => {
            updateReaderPreference('bg', colour)
          }}
        />
      </div>
      {customColours && (
        <button
          type='button'
          onClick={() => {
            selectReaderTheme(preferences.themeId)
          }}
          className='text-xs font-medium text-primary hover:underline'
        >
          Revenir aux couleurs du thème
        </button>
      )}
    </SettingsSection>
  )
}
