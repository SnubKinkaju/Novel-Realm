import type { ReactNode } from 'react'
import { LogoIcon } from '@/components/logo/ui/logo'

interface AuthLayoutProps {
  children: ReactNode
}

/** The frame of the sign-in and sign-up pages: the brand above a centred form card, on the dark theme. */
export function AuthLayout({ children }: Readonly<AuthLayoutProps>) {
  return (
    <div className='dark flex min-h-screen flex-col bg-background text-foreground'>
      <main className='flex flex-1 items-center justify-center px-6 py-12'>
        <div className='w-full max-w-sm space-y-8'>
          <header className='flex flex-col items-center gap-4 text-center'>
            <LogoIcon className='h-12 w-12' />
            <div className='space-y-1.5'>
              <h1 className='text-3xl font-bold tracking-tight'>
                Novel<span className='text-primary'>Realm</span>
              </h1>
              <p className='text-sm text-muted-foreground'>Découvrez des centaines de nouvelles histoires.</p>
            </div>
          </header>

          {children}
        </div>
      </main>

      <footer className='px-6 py-8 text-center text-xs text-muted-foreground'>© 2026 NovelRealm. Tous droits réservés.</footer>
    </div>
  )
}
