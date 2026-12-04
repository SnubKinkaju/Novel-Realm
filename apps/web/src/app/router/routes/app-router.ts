import type { QueryClient } from '@tanstack/react-query'
import { createBrowserRouter } from 'react-router'
import { createRoutes } from './app.routes'

export function createAppRouter(client: QueryClient) {
  return createBrowserRouter(createRoutes(client))
}
