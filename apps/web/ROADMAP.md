# Roadmap of the web site

The features the web site of Novel Realm could still gain to become a complete reader of web novels, in the manner of Royal Road, ScribbleHub or WebNovel. This is a list of prioritised ideas, not a commitment: an item is ticked off by moving it to [In place](#in-place) when it ships.

Each item carries a priority, and two marks where they apply:

| Mark | Meaning |
|---|---|
| Core | Needed to call the site complete. |
| Comfort | Clearly improves the experience. |
| Ambition | Sets the site apart, or makes it a platform. |
| API | Needs work in the API first, or depends on it. |
| Issue | Already tracked by a GitHub issue. |

## In place

What the site already does, so that the rest of the list reads as what is missing:

- **Accounts.** Sign-up, sign-in with an email and a password or with Google, sign-out, the session cookie renewed by the API, pages guarded by the session.
- **Catalogue.** A home page with featured novels, a "continue reading" shelf and shelves by genre; an explorer with search, genre and status filters, sorts and infinite scrolling; the detail of a novel with its rating, its chapters marked as read, and a "continue reading" button.
- **Reviews.** A rating and a text per reader on each novel, the average and the distribution of the ratings.
- **Library.** Following a novel, a reading status per novel with a filter by status, custom categories, a grid or a list view.
- **Reader.** The chapter text, previous and next chapter, a progress rail, marking a chapter as read, the scroll position saved and restored, favourite chapters, and the reading settings: four themes, typography and layout, stored with the account.
- **History.** The chapters read, paged, sorted by date or by novel, filtered by novel, with a purge.
- **Profile.** Avatar, banner, pseudo and bio, reading statistics, the theme and the accent colour, password change and account deletion.
- **Administration.** The admin page of the ingestion: import a novel from its source and follow the imports live.
- **Foundations.** The generated types of the API contract, TanStack Query for every request, unit tests with Vitest, end-to-end tests with Playwright, an error page for the routes.

## 1. Reading and the reader

The heart of the product, where readers stay or leave.

- Core: a quick table of contents from the reader, with a jump to any chapter and a search among chapters.
- Core: keyboard navigation in the reader (arrows for the previous and next chapter, `j` and `k` to scroll).
- Comfort: the estimated reading time of a chapter, remaining and total.
- Comfort: an immersive mode that hides the navigation bar while scrolling.
- Comfort: endless scrolling across chapters, loading the next one at the bottom of the page.
- Comfort: a paged mode, like an e-reader, beside scrolling.
- Comfort: named bookmarks inside a chapter. API.
- Ambition: personal highlights and notes on passages. API.
- Ambition: text to speech, to listen to a chapter.
- Ambition: automatic scrolling at an adjustable speed.
- Ambition: illustrations inside the text, which depends on the format of the content. API, Issue #16.

## 2. Discovery and the catalogue

- Core: a richer detail page: number of readers, date of the last update, tags. API.
- Core: a "latest chapters of the novels I follow" shelf on the home page. API, Issue #14.
- Comfort: advanced search: several genres (all or any), excluded genres, filters on chapter count, length, year and minimum rating.
- Comfort: search that ignores accents (`unaccent`), postponed in the API. API.
- Comfort: more sorts: best rated, trending, recently updated, chapter count. API.
- Comfort: similar novels on the detail page, and recommendations from what the reader read. API.
- Comfort: an author page with all their novels, and landing pages per genre or tag.
- Comfort: completion in the search bar, and recent searches.
- Ambition: rankings of the week and the month. API.
- Ambition: editorial collections and themed selections. API.
- Ambition: tags beside the genres, to search and filter by. API, related to issue #16.

## 3. The library

- Core: sorting the library by last update, progress or title.
- Comfort: search inside the library.
- Comfort: a "new chapters" badge per novel since the last visit. API.
- Comfort: pinned novels at the top of the library.
- Ambition: reordering the shelves by drag and drop, with a custom order. API.
- Ambition: import and export of the library as JSON or CSV. API.

## 4. Notifications and new chapters

The Android app already has the notification bell of replies and mentions; the site has none yet.

- Core: the notification bell and its list, as in the app. API exists.
- Core: notifications of new chapters for the novels followed. API.
- Comfort: a "new" badge on the cards of followed novels. API.
- Comfort: notification preferences, global and per novel. API.
- Comfort: emails of new chapters and a weekly summary, the API already sending mail. API.
- Ambition: browser push notifications, as a PWA. API.
- Ambition: an activity feed of the novels followed.

## 5. Community

The Android app already has chapter comments with replies, mentions, reactions, votes and GIFs, comments on single paragraphs, quotes and public profiles; the site has none of them yet.

- Core: chapter comments, as in the app. API exists.
- Comfort: comments and reactions on paragraphs, as in the app. API exists.
- Comfort: public profiles of other readers, and the "my comments" page, as in the app. API exists.
- Comfort: spoiler tags in comments and reviews.
- Comfort: reporting a comment or a review, into a moderation queue. API.
- Ambition: following other readers. API.
- Ambition: public reading lists to share. API.
- Ambition: sharing a novel, with an OpenGraph card. API.
- Ambition: a forum per novel. API.

## 6. Account and profile

- Core: forgotten password and reset by email. API.
- Core: email verification at sign-up. API.
- Comfort: export of the account's data. API.
- Comfort: active sessions, to see and revoke them. API.
- Ambition: gamification: badges, levels, reading goals.
- Ambition: two-factor authentication. API.

## 7. Writing and publishing

Only if the project aims at a platform for authors.

- Ambition: an author space: publish a novel, a chapter editor. API.
- Ambition: drafts and scheduled publication. API.
- Ambition: an author dashboard: views, readers, followers. API.
- Ambition: monetisation: premium chapters, tips, subscriptions. API.

## 8. Administration and moderation

- Comfort: roles and permissions (admin, moderator, reader). API.
- Comfort: a back office to manage novels, genres, tags and users. API.
- Ambition: a moderation queue for comments, reviews and reports. API.
- Ambition: a dashboard of usage: readers, popular novels. API.

## 9. Content and data model

Foundations that unlock several features above.

- Core: volumes, to group chapters. API, Issue #16.
- Core: rich content: Markdown or HTML, author notes, images. API, Issue #16.
- Comfort: tags and source metadata (original language, year, translator, source address). API, partly issue #17.
- Comfort: audit columns (`created_by`, `updated_at`). API, Issue #17.
- Ambition: locked or premium chapters.

## 10. Quality, accessibility and languages

- Core: global feedback of actions, with toasts for success and failure, where most errors are shown inline today.
- Core: a dedicated not-found page, where an unknown address now redirects to the home page.
- Core: accessibility everywhere: visible focus, ARIA on menus and dialogs, full keyboard navigation, contrast.
- Comfort: an English interface beside the French one, with a language selector.
- Comfort: consistent loading states, skeletons everywhere and no layout shift.
- Ambition: a PWA that installs and reads the chapters of followed novels offline. API.
- Ambition: search engine optimisation of the public pages: meta tags, OpenGraph, perhaps server rendering.

## 11. Technical foundations

Not features for the reader, but what makes the rest simpler and sturdier.

- Comfort: optimistic updates for the library, the progress and "mark as read", for an instant interface.
- Comfort: a reusable confirmation dialog, generalising the one that purges the history.
- Comfort: legal pages in the footer: legal notice, privacy, terms of use.
- Ambition: Storybook for the shared components and the primitives of `src/components/`.
- Ambition: finer handling of network errors: retries, an offline mode, a "connection lost" banner.

## Suggested next steps

A pragmatic order for the most visible gain:

1. The chapter comments and the notification bell of the app, whose API already exists.
2. A table of contents and keyboard navigation in the reader.
3. Toasts and a not-found page: small, with a large perceived effect.
4. Sorting and search in the library.
5. Notifications of new chapters for the novels followed. API.
6. Forgotten password and email verification. API.
7. Volumes and rich content, which unlock the advanced reader. API, Issue #16.
