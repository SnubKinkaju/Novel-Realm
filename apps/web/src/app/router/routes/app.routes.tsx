import { redirect, type RouteObject } from 'react-router'
import { paths } from '@/lib/routing/paths.constants'
import { AppLayout } from '../../shell/ui/app-layout/app-layout'
import { RouteErrorBoundary } from '../ui/route-error-boundary'

/**
 * Any other path leads to the download page through a loader, before anything renders: the links of the former site
 * still land somewhere, among them `/profil`, where the Google sign-in of the API sends the browser back.
 */
export function createRoutes(): RouteObject[] {
  return [
    {
      element: <AppLayout />,
      ErrorBoundary: RouteErrorBoundary,
      children: [
        { index: true, lazy: () => import('@/pages/release/download.page') },
        { path: '*', loader: () => redirect(paths.home) },
      ],
    },
  ]
}
