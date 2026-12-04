import { QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router/dom'
import { applyStoredAccent } from '@/modules/preferences'
import { createAppRouter } from '../router/routes/app-router'
import { createQueryClient } from './query-client.config'

/** Renders the site into its container, the remembered accent applied first so that the page never flashes another. */
export function startApp(container: HTMLElement): void {
  applyStoredAccent()

  const client = createQueryClient()
  const router = createAppRouter(client)

  createRoot(container).render(
    <StrictMode>
      <QueryClientProvider client={client}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </StrictMode>,
  )
}
