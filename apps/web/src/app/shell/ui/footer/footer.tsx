import { BookOpen01Icon, DiscordIcon, GithubIcon, NewTwitterIcon } from '@hugeicons/core-free-icons'
import type { IconSvgElement } from '@hugeicons/react'
import { useQuery } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { Icon } from '@/components/icon/ui/icon'
import { genresQuery } from '@/lib/queries/genres.queries'
import { paths } from '@/lib/routing/paths.constants'

interface FooterLink {
  label: string
  to: string
}

const FOOTER_GENRE_COUNT = 6

const EXPLORE_LINKS: readonly FooterLink[] = [
  { label: 'Tous les novels', to: paths.explorer },
  { label: 'Populaires', to: `${paths.explorer}?sort=popularity` },
  { label: 'Nouveautés', to: paths.explorer },
]

const SPACE_LINKS: readonly FooterLink[] = [
  { label: 'Accueil', to: paths.home },
  { label: 'Ma bibliothèque', to: paths.library },
  { label: 'Historique', to: paths.history },
  { label: 'Mon compte', to: paths.profile },
]

const SOCIALS: readonly { label: string; href: string; icon: IconSvgElement }[] = [
  { label: 'Discord', href: '#', icon: DiscordIcon },
  { label: 'X (Twitter)', href: '#', icon: NewTwitterIcon },
  { label: 'GitHub', href: '#', icon: GithubIcon },
]

function FooterAnchor({ to, children }: Readonly<{ to: string; children: ReactNode }>) {
  return (
    <Link to={to} className='text-sm text-muted-foreground transition-colors hover:text-primary'>
      {children}
    </Link>
  )
}

function FooterColumn({ title, links }: Readonly<{ title: string; links: readonly FooterLink[] }>) {
  return (
    <div>
      <h3 className='text-xs font-semibold uppercase tracking-wider text-muted-foreground'>{title}</h3>
      <ul className='mt-4 space-y-2.5'>
        {links.map((link) => (
          <li key={link.label}>
            <FooterAnchor to={link.to}>{link.label}</FooterAnchor>
          </li>
        ))}
      </ul>
    </div>
  )
}

function FooterBrand() {
  return (
    <div className='col-span-2 md:col-span-1'>
      <Link to={paths.home} aria-label='Accueil' className='inline-flex items-center gap-2'>
        <span className='grid size-9 place-items-center rounded-xl bg-linear-to-br from-primary to-primary-active text-primary-foreground shadow-lg shadow-primary/30'>
          <Icon icon={BookOpen01Icon} size={19} strokeWidth={2.4} />
        </span>
        <span className='font-heading text-lg font-extrabold tracking-tight'>
          Novel<span className='text-primary'>Realm</span>
        </span>
      </Link>
      <p className='mt-4 max-w-xs text-sm leading-relaxed text-muted-foreground'>
        Votre destination pour les light novels et web-novels, à lire en français.
      </p>
      <div className='mt-5 flex gap-2'>
        {SOCIALS.map((social) => (
          <a
            key={social.label}
            href={social.href}
            aria-label={social.label}
            className='grid size-9 place-items-center rounded-full border border-border text-muted-foreground transition-colors hover:border-primary/40 hover:bg-secondary hover:text-foreground'
          >
            <Icon icon={social.icon} size={18} />
          </a>
        ))}
      </div>
    </div>
  )
}

/** The first genres of the catalogue, each opening the explorer on it; a link to every genre until they load. */
function useGenreLinks(): FooterLink[] {
  const genres = useQuery(genresQuery).data ?? []
  const shown = genres.slice(0, FOOTER_GENRE_COUNT)

  if (shown.length === 0) return [{ label: 'Tous les genres', to: paths.explorer }]

  return shown.map((genre) => ({ label: genre.name, to: `${paths.explorer}?genreId=${String(genre.id)}` }))
}

/** The footer of every signed-in page: brand and networks, columns of links, and the bottom strip. */
export function Footer() {
  const genreLinks = useGenreLinks()
  const year = new Date().getFullYear()

  return (
    <footer className='relative border-t border-border/60'>
      <div className='absolute inset-x-0 top-0 h-px bg-linear-to-r from-transparent via-primary/50 to-transparent' />
      <div aria-hidden className='pointer-events-none absolute inset-0 -z-10 overflow-hidden'>
        <div className='absolute -top-24 left-1/2 size-72 -translate-x-1/2 rounded-full bg-primary/10 blur-3xl' />
      </div>

      <div className='mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:py-14'>
        <div className='grid grid-cols-2 gap-8 md:grid-cols-4 lg:gap-12'>
          <FooterBrand />
          <FooterColumn title='Explorer' links={EXPLORE_LINKS} />
          <FooterColumn title='Genres' links={genreLinks} />
          <FooterColumn title='Mon espace' links={SPACE_LINKS} />
        </div>

        <div className='mt-12 flex flex-col items-center justify-between gap-4 border-t border-border/60 pt-6 sm:flex-row'>
          <p className='text-xs text-muted-foreground'>© {year} Novel Realm — projet d'apprentissage.</p>
          {/* The server has no invitation yet: a button, where the old placeholder link only jumped to the top. */}
          <button
            type='button'
            title='Bientôt'
            className='inline-flex items-center gap-2 rounded-full bg-secondary px-4 py-2 text-sm font-semibold text-foreground transition-colors hover:bg-accent'
          >
            <Icon icon={DiscordIcon} size={18} className='text-primary' />
            Rejoins-nous sur Discord
          </button>
        </div>
      </div>
    </footer>
  )
}
