/**
 * The paths of the site. They are user-visible and the API's Google sign-in redirect points at `/profil`, so they keep
 * their French names.
 */
export const paths = {
  home: '/',
  explorer: '/explorer',
  library: '/novels',
  history: '/historique',
  notifications: '/notifications',
  novel: (novelId: number | string) => `/novels/${String(novelId)}`,
  chapter: (novelId: number | string, chapterId: number | string) => `/novels/${String(novelId)}/chapters/${String(chapterId)}`,
  profile: '/profil',
  admin: '/admin',
  login: '/login',
  register: '/register',
} as const

/** The patterns the router matches, beside the paths links build. */
export const routePatterns = {
  novel: '/novels/:id',
  chapter: '/novels/:novelId/chapters/:chapterId',
} as const
