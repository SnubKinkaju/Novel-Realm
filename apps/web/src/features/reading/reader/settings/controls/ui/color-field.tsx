interface ColorFieldProps {
  label: string
  value: string
  onChange: (color: string) => void
}

export function ColorField({ label, value, onChange }: Readonly<ColorFieldProps>) {
  return (
    <label className='flex cursor-pointer items-center gap-2 rounded-lg border border-border p-2'>
      <input
        type='color'
        value={value}
        onChange={(event) => {
          onChange(event.target.value)
        }}
        aria-label={`Couleur du ${label.toLowerCase()}`}
        className='size-7 shrink-0 cursor-pointer rounded bg-transparent'
      />
      <span className='text-sm text-muted-foreground'>{label}</span>
    </label>
  )
}
