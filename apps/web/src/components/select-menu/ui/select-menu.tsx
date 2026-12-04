import { ArrowDown01Icon, Tick02Icon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { AnimatePresence } from 'motion/react'
import { useRef, useState } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { PopoverPanel } from '@/components/popover-panel/ui/popover-panel'
import { useDismiss } from '@/hooks/use-dismiss'
import { cn } from '@/lib/styling/class-names'

export interface SelectOption<T extends string> {
  value: T
  label: string
  /** The class of an optional coloured dot, such as `bg-primary`. */
  dot?: string
}

interface SelectMenuProps<T extends string> {
  value: T
  options: SelectOption<T>[]
  onChange: (value: T) => void
  /** The accessible name of the trigger. */
  label: string
  icon?: IconSvgElement
  /** Hides the current value below `sm`, to save room in a toolbar. */
  compactLabel?: boolean
  align?: 'start' | 'end'
  className?: string
}

function OptionDot({ dot }: { dot: string | undefined }) {
  return dot !== undefined && dot !== '' ? <span className={cn('size-1.5 shrink-0 rounded-full', dot)} /> : null
}

/**
 * The site's select: a pill trigger and an animated panel, one row per option and a tick on the current one. It
 * replaces the native `<select>`, whose look the operating system imposes and which clashes with the dark theme; the
 * library and the explorer share it so that every filter and sort looks the same.
 */
export function SelectMenu<T extends string>({
  value,
  options,
  onChange,
  label,
  icon,
  compactLabel,
  align = 'end',
  className,
}: Readonly<SelectMenuProps<T>>) {
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null)
  const current = options.find((option) => option.value === value) ?? options[0]

  useDismiss(container, open, () => {
    setOpen(false)
  })

  return (
    <div ref={container} className={cn('relative shrink-0', className)}>
      <button
        type='button'
        onClick={() => {
          setOpen((wasOpen) => !wasOpen)
        }}
        aria-haspopup='menu'
        aria-expanded={open}
        aria-label={label}
        className='inline-flex h-10 max-w-52 items-center gap-2 rounded-xl bg-secondary px-3.5 text-sm font-medium text-foreground transition-colors hover:bg-accent'
      >
        {icon !== undefined && <Icon icon={icon} size={15} className='shrink-0 text-muted-foreground' />}
        <OptionDot dot={current?.dot} />
        <span className={cn('truncate', compactLabel === true && 'hidden sm:block')}>{current?.label}</span>
        <Icon
          icon={ArrowDown01Icon}
          size={15}
          className={cn('shrink-0 text-muted-foreground transition-transform', open && 'rotate-180')}
        />
      </button>

      <AnimatePresence>
        {open && (
          <PopoverPanel
            className={cn(
              'absolute top-12 z-40 max-h-80 w-56 overflow-y-auto rounded-xl border border-border bg-popover p-1.5 shadow-2xl shadow-background/50',
              align === 'end' ? 'right-0' : 'left-0',
            )}
          >
            {options.map((option) => (
              <button
                key={option.value}
                type='button'
                role='menuitemradio'
                aria-checked={option.value === value}
                onClick={() => {
                  onChange(option.value)
                  setOpen(false)
                }}
                className={cn(
                  'flex w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-sm transition-colors hover:bg-secondary',
                  option.value === value ? 'font-semibold text-foreground' : 'text-muted-foreground hover:text-foreground',
                )}
              >
                <OptionDot dot={option.dot} />
                <span className='min-w-0 flex-1 truncate'>{option.label}</span>
                {option.value === value && <Icon icon={Tick02Icon} size={15} strokeWidth={2.5} className='shrink-0 text-primary' />}
              </button>
            ))}
          </PopoverPanel>
        )}
      </AnimatePresence>
    </div>
  )
}
