import { BookOpen01Icon, EyeIcon } from '@hugeicons/core-free-icons'
import { READER_WIDTH_IDS, READER_WIDTHS, updateReaderPreference, useReaderPreferences } from '@/modules/preferences'
import { PillGroup } from '../../controls/ui/pill-group'
import { SettingsSection } from '../../controls/ui/settings-section'
import { ToggleSwitch } from '../../controls/ui/toggle-switch'

const WIDTH_OPTIONS = READER_WIDTH_IDS.map((id) => ({ label: READER_WIDTHS[id].label, value: id }))

/** The width of the text column, and the focus mode that hides the header. */
export function LayoutSettings() {
  const { preferences } = useReaderPreferences()

  return (
    <>
      <SettingsSection icon={BookOpen01Icon} title='Mise en page'>
        <PillGroup
          columns={2}
          value={preferences.widthId}
          onChange={(widthId) => {
            updateReaderPreference('widthId', widthId)
          }}
          options={WIDTH_OPTIONS}
        />
      </SettingsSection>

      <SettingsSection icon={EyeIcon} title='Confort'>
        <ToggleSwitch
          label="Mode focus (masque l'en-tête)"
          checked={preferences.focusMode}
          onChange={(focusMode) => {
            updateReaderPreference('focusMode', focusMode)
          }}
        />
      </SettingsSection>
    </>
  )
}
