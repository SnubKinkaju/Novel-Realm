import { AccentPicker } from './accent-picker'
import { ReaderSettingsSummary } from './reader-settings-summary'

/** The Appearance tab: the site's accent, and the reader's settings shared with the reader and the account. */
export function AppearanceSettings() {
  return (
    <div className='space-y-5'>
      <AccentPicker />
      <ReaderSettingsSummary />
    </div>
  )
}
