import type { QueryClient } from '@tanstack/react-query'
import { Navigate, type RouteObject } from 'react-router'
import { FullPageLoader } from '@/components/full-page-loader/ui/full-page-loader'
import { paths, routePatterns } from '@/lib/routing/paths.constants'
import { AppLayout } from '../../shell/ui/app-layout/app-layout'
import { adminMiddleware, authMiddleware, guestMiddleware } from '../middleware/session.middleware'
import { RootRoute } from '../ui/root-route'
import { RouteErrorBoundary } from '../ui/route-error-boundary'

/**
 * The route tree: the sign-in pages for visitors, the signed-in pages inside the shell, the reader on its own page.
 * Every page is a lazy route module exporting `Component`, and the session middleware guards each branch.
 */
export function createRoutes(client: QueryClient): RouteObject[] {
  return [
    {
      element: <RootRoute />,
      HydrateFallback: FullPageLoader,
      ErrorBoundary: RouteErrorBoundary,
      children: [
        {
          middleware: [guestMiddleware(client)],
          children: [
            { path: paths.login, lazy: () => import('@/pages/auth/login.page') },
            { path: paths.register, lazy: () => import('@/pages/auth/register.page') },
          ],
        },
        {
          middleware: [authMiddleware(client)],
          children: [
            {
              element: <AppLayout />,
              ErrorBoundary: RouteErrorBoundary,
              children: [
                { index: true, lazy: () => import('@/pages/catalog/home.page') },
                { path: paths.explorer, lazy: () => import('@/pages/catalog/explorer.page') },
                { path: paths.library, lazy: () => import('@/pages/library/library.page') },
                { path: paths.history, lazy: () => import('@/pages/reading/history.page') },
                { path: paths.notifications, lazy: () => import('@/pages/notification/notifications.page') },
                { path: routePatterns.novel, lazy: () => import('@/pages/catalog/novel-detail.page') },
                { path: paths.profile, lazy: () => import('@/pages/account/profile.page') },
                { path: paths.admin, middleware: [adminMiddleware(client)], lazy: () => import('@/pages/ingestion/admin.page') },
              ],
            },
            { path: routePatterns.chapter, lazy: () => import('@/pages/reading/chapter-reader.page') },
          ],
        },
        { path: '*', element: <Navigate to={paths.home} replace /> },
      ],
    },
  ]
}
