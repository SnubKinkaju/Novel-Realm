import { Bookshelf01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Reveal } from '@/components/reveal/ui/reveal'
import { cn } from '@/lib/styling/class-names'

// Counts read with French digit grouping, like the rest of the copy.
const COUNT_LOCALE = 'fr-FR'

interface LibraryHeroProps {
  followedCount: number
  categoryCount: number
  /** The chapters left to read across every followed novel. */
  remainingCount: number
}

function HeroStat({ value, label, className }: Readonly<{ value: number; label: string; className?: string }>) {
  return (
    <div className={cn('px-6', className)}>
      <dd className='font-heading text-4xl font-extrabold leading-none tabular-nums'>{value.toLocaleString(COUNT_LOCALE)}</dd>
      <dt className='mt-1.5 text-[11px] font-semibold uppercase tracking-[0.18em] text-muted-foreground'>{label}</dt>
    </div>
  )
}

/** The head of the library: its title over a glow, and how many novels, shelves and chapters to read it holds. */
export function LibraryHero({ followedCount, categoryCount, remainingCount }: Readonly<LibraryHeroProps>) {
  return (
    <header className='relative overflow-hidden border-b border-border/60'>
      <div aria-hidden className='pointer-events-none absolute inset-0 -z-10'>
        <div className='absolute -right-24 -top-32 size-96 rounded-full bg-primary/15 blur-3xl' />
        <div className='absolute -left-24 top-8 size-72 rounded-full bg-primary/8 blur-3xl' />
        <div className='absolute inset-0 bg-linear-to-b from-transparent to-background' />
      </div>

      <div className='mx-auto max-w-7xl px-4 py-12 sm:px-6 sm:py-14'>
        <Reveal>
          <div className='flex flex-wrap items-end justify-between gap-x-10 gap-y-8'>
            <div>
              <span className='inline-flex items-center gap-2 rounded-full border border-primary/30 bg-primary/10 px-3 py-1 text-xs font-semibold uppercase tracking-[0.2em] text-primary'>
                <Icon icon={Bookshelf01Icon} size={14} strokeWidth={2.2} />
                Ma collection
              </span>
              <h1 className='mt-4 font-heading text-4xl font-extrabold tracking-tight sm:text-5xl'>
                Ma <span className='bg-linear-to-r from-primary to-primary-active bg-clip-text text-transparent'>bibliothèque</span>
              </h1>
              <p className='mt-3 max-w-md text-sm leading-relaxed text-muted-foreground'>
                Vos romans suivis, rangés dans vos étagères — reprenez votre lecture là où vous l'avez laissée.
              </p>
            </div>

            <dl className='flex divide-x divide-border/60'>
              <HeroStat value={followedCount} label='Romans suivis' className='pl-0' />
              <HeroStat value={categoryCount} label='Étagères' />
              <HeroStat value={remainingCount} label='Chapitres à lire' />
            </dl>
          </div>
        </Reveal>
      </div>
    </header>
  )
}
