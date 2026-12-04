import { NuqsAdapter } from 'nuqs/adapters/react-router/v7'
import { Outlet } from 'react-router'

/** The root of every route: the URL-state adapter must sit inside the router, which it reads. */
export function RootRoute() {
  return (
    <NuqsAdapter>
      <Outlet />
    </NuqsAdapter>
  )
}
