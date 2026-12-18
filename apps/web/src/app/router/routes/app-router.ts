import { createBrowserRouter } from 'react-router'
import { createRoutes } from './app.routes'

export function createAppRouter() {
  return createBrowserRouter(createRoutes())
}
