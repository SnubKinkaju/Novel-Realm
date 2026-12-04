import { Search01Icon } from '@hugeicons/core-free-icons'
import type { RefObject, SubmitEvent } from 'react'
import { Icon } from '@/components/icon/ui/icon'
import { cn } from '@/lib/styling/class-names'

interface NavbarSearchProps {
  term: string
  onTermChange: (term: string) => void
  onSearch: () => void
  /** The desktop field shows the Cmd+K hint and receives the shortcut's focus. */
  shortcut?: RefObject<HTMLInputElement | null>
}

/** The search field of the bar: submitting it opens the explorer on the term. */
export function NavbarSearch({ term, onTermChange, onSearch, shortcut }: Readonly<NavbarSearchProps>) {
  function submit(event: SubmitEvent) {
    event.preventDefault()
    onSearch()
  }

  return (
    <form onSubmit={submit} className={shortcut === undefined ? 'relative' : 'relative hidden lg:block'}>
      <span className='pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground'>
        <Icon icon={Search01Icon} size={16} />
      </span>
      <input
        ref={shortcut}
        value={term}
        onChange={(event) => {
          onTermChange(event.target.value)
        }}
        placeholder='Rechercher un roman…'
        aria-label='Rechercher'
        className={cn(
          'rounded-full border border-transparent bg-secondary pl-9 text-sm text-foreground outline-none placeholder:text-muted-foreground focus:border-ring/60 focus:bg-input',
          shortcut === undefined ? 'h-10 w-full pr-3' : 'h-9 w-60 pr-12 transition-colors',
        )}
      />
      {shortcut !== undefined && (
        <kbd className='pointer-events-none absolute right-2 top-1/2 -translate-y-1/2 rounded border border-border bg-background px-1.5 py-0.5 text-[10px] font-medium text-muted-foreground'>
          ⌘K
        </kbd>
      )}
    </form>
  )
}
