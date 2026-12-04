import { Outlet } from 'react-router'
import { Footer } from '../footer/footer'
import { Navbar } from '../navbar/navbar'

/**
 * The frame of the signed-in pages: the bar, the page, the footer. The flex column keeps the footer at the bottom of a
 * short page; each page sets its own width.
 */
export function AppLayout() {
  return (
    <div className='dark flex min-h-screen flex-col bg-background text-foreground'>
      <Navbar />
      <main className='flex-1'>
        <Outlet />
      </main>
      <Footer />
    </div>
  )
}
