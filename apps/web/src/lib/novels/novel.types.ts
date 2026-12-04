import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

/** A novel as the catalogue lists it. */
export type Novel = Schemas['NovelResponse']

/** A novel with its genres and its rating, as its page shows it. */
export type NovelDetail = Schemas['NovelDetailResponse']

export type NovelStatus = Schemas['NovelStatus']

/** A chapter of a novel's table of contents, without its text. */
export type Chapter = Schemas['ChapterResponse']

export type Genre = Schemas['GenreResponse']
