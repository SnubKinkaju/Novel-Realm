import { TextAlignJustifyCenterIcon, TextAlignLeftIcon, TextFontIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { Icon } from '@/components/icon/ui/icon'
import {
  FONT_SIZE_RANGE,
  LINE_HEIGHT_RANGE,
  PARAGRAPH_GAP_RANGE,
  READER_FONT_IDS,
  READER_FONTS,
  READER_WEIGHTS,
  updateReaderPreference,
  useReaderPreferences,
} from '@/modules/preferences'
import { PillGroup, type PillOption } from '../../controls/ui/pill-group'
import { RangeField } from '../../controls/ui/range-field'
import { SettingsSection } from '../../controls/ui/settings-section'

function AlignLabel({ icon, text }: Readonly<{ icon: IconSvgElement; text: string }>) {
  return (
    <>
      <Icon icon={icon} size={16} />
      {text}
    </>
  )
}

const FONT_OPTIONS = READER_FONT_IDS.map((id) => ({ label: READER_FONTS[id].label, value: id }))
const WEIGHT_OPTIONS = READER_WEIGHTS.map((weight) => ({ label: weight.label, value: weight.value }))
const ALIGN_OPTIONS: PillOption<boolean>[] = [
  { label: <AlignLabel icon={TextAlignLeftIcon} text='Gauche' />, value: false },
  { label: <AlignLabel icon={TextAlignJustifyCenterIcon} text='Justifié' />, value: true },
]

// The sliders step by tenths, which floating point turns into 1.7000000000000002.
const toTenth = (value: number) => Math.round(value * 10) / 10

/** The font, its size and weight, the spacing of lines and paragraphs, and the alignment. */
export function TypographySettings() {
  const { preferences } = useReaderPreferences()

  return (
    <SettingsSection icon={TextFontIcon} title='Typographie'>
      <PillGroup
        columns={3}
        value={preferences.fontId}
        onChange={(fontId) => {
          updateReaderPreference('fontId', fontId)
        }}
        options={FONT_OPTIONS}
      />
      <RangeField
        label='Taille'
        display={`${String(preferences.fontSize)} px`}
        value={preferences.fontSize}
        range={FONT_SIZE_RANGE}
        onChange={(size) => {
          updateReaderPreference('fontSize', size)
        }}
      />
      <RangeField
        label='Interligne'
        display={preferences.lineHeight.toFixed(1)}
        value={preferences.lineHeight}
        range={LINE_HEIGHT_RANGE}
        onChange={(height) => {
          updateReaderPreference('lineHeight', toTenth(height))
        }}
      />
      <RangeField
        label='Espacement des paragraphes'
        display={preferences.paragraphGap.toFixed(1)}
        value={preferences.paragraphGap}
        range={PARAGRAPH_GAP_RANGE}
        onChange={(gap) => {
          updateReaderPreference('paragraphGap', toTenth(gap))
        }}
      />
      <div>
        <p className='mb-2 text-sm font-medium'>Graisse</p>
        <PillGroup
          columns={3}
          value={preferences.fontWeight}
          onChange={(weight) => {
            updateReaderPreference('fontWeight', weight)
          }}
          options={WEIGHT_OPTIONS}
        />
      </div>
      <div>
        <p className='mb-2 text-sm font-medium'>Alignement</p>
        <PillGroup
          columns={2}
          value={preferences.justify}
          onChange={(justify) => {
            updateReaderPreference('justify', justify)
          }}
          options={ALIGN_OPTIONS}
        />
      </div>
    </SettingsSection>
  )
}
