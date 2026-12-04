import { Compass01Icon } from '@hugeicons/core-free-icons'
import { Icon } from '@/components/icon/ui/icon'
import { Reveal } from '@/components/reveal/ui/reveal'
import { cn } from '@/lib/styling/class-names'

interface ExplorerHeroProps {
  /** The novels matching the search, or null until the first page answers. */
  novelCount: number | null
  /** The genres of the catalogue, or null until they load. */
  genreCount: number | null
}

/** A key figure of the hero, matching the library's. */
function HeroStat({ value, label, className }: Readonly<{ value: number | null; label: string; className?: string }>) {
  return (
    <div className={cn('px-6', className)}>
      <dd className='font-heading text-4xl font-extrabold leading-none tabular-nums sm:text-5xl'>
        {value === null ? <span className='text-muted-foreground/40'>—</span> : value.toLocaleString('fr-FR')}
      </dd>
      <dt className='mt-1.5 text-[11px] font-semibold uppercase tracking-[0.18em] text-muted-foreground'>{label}</dt>
    </div>
  )
}

/** The head of the explorer: its title and the size of the catalogue. */
export function ExplorerHero({ novelCount, genreCount }: Readonly<ExplorerHeroProps>) {
  return (
    <header className='relative overflow-hidden'>
      <div aria-hidden className='pointer-events-none absolute inset-0 -z-10'>
        <div className='absolute -right-24 -top-32 size-104 rounded-full bg-primary/20 blur-3xl' />
        <div className='absolute -left-24 top-4 size-72 rounded-full bg-primary/10 blur-3xl' />
        <div className='absolute inset-0 bg-linear-to-b from-transparent to-background' />
      </div>

      <div className='mx-auto max-w-7xl px-4 pb-10 pt-12 sm:px-6 sm:pb-12 sm:pt-16'>
        <Reveal>
          <div className='flex flex-wrap items-end justify-between gap-x-10 gap-y-8'>
            <div className='max-w-2xl'>
              <span className='inline-flex items-center gap-2 rounded-full border border-primary/30 bg-primary/10 px-3 py-1 text-xs font-semibold uppercase tracking-[0.2em] text-primary'>
                <Icon icon={Compass01Icon} size={14} strokeWidth={2.5} />
                Catalogue
              </span>
              <h1 className='mt-4 font-heading text-5xl font-extrabold uppercase leading-[0.92] tracking-tight sm:text-6xl lg:text-7xl'>
                Parcourir
                <br />
                <span className='bg-linear-to-r from-primary to-primary-active bg-clip-text text-transparent'>les novels</span>
              </h1>
              <p className='mt-5 max-w-lg text-sm leading-relaxed text-muted-foreground sm:text-base'>
                Explorez toute la collection. Filtrez par genre, statut et tri pour dénicher votre prochaine lecture.
              </p>
            </div>

            <dl className='flex divide-x divide-border/60'>
              <HeroStat value={novelCount} label='Novels' className='pl-0' />
              <HeroStat value={genreCount} label='Genres' />
            </dl>
          </div>
        </Reveal>
      </div>
    </header>
  )
}
