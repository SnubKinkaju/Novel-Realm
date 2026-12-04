import type { paths } from './schema'

export type ApiMethod = 'get' | 'post' | 'put' | 'patch' | 'delete'

export type ApiPath<M extends ApiMethod> = {
  [P in keyof paths]: paths[P] extends Record<M, unknown> ? P : never
}[keyof paths]

export type Operation<P extends keyof paths, M extends ApiMethod> = paths[P] extends Record<M, infer O> ? O : never
