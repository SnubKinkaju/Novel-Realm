/** A spinner over the whole page, while the session is read. */
export function FullPageLoader() {
  return (
    <div className='flex min-h-screen items-center justify-center bg-background'>
      <div role='status' aria-label='Chargement' className='size-8 animate-spin rounded-full border-2 border-muted border-t-primary' />
    </div>
  )
}
