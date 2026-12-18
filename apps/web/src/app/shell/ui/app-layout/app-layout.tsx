import { Outlet } from 'react-router'
import { LogoIcon } from '@/components/logo/ui/logo'

export function AppLayout() {
  return (
    <div className='dark flex min-h-screen flex-col bg-background text-foreground'>
      <header className='mx-auto flex w-full max-w-3xl items-center gap-3 px-6 py-5'>
        <LogoIcon />
        <span className='font-heading text-lg font-bold tracking-tight'>Novel Realm</span>
      </header>
      <main className='flex-1'>
        <Outlet />
      </main>
    </div>
  )
}
