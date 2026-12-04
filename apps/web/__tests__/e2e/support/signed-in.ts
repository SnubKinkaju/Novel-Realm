import { test as base } from '@playwright/test'
import { catalogNovel, deleteAccount, newAccount, register, signIn, type Account, type CatalogNovel } from './stack-api'

interface SignedInFixtures {
  /** A new account, signed in within the page's context and deleted after the spec. */
  account: Account
}

interface CatalogFixtures {
  novel: CatalogNovel
}

export const test = base.extend<SignedInFixtures, CatalogFixtures>({
  // Automatic: every spec of this test runs signed in, whether it reads the account or not.
  account: [
    async ({ context }, provide) => {
      const account = newAccount()

      await register(context.request, account)
      await signIn(context.request, account)
      await provide(account)
      await deleteAccount(context.request)
    },
    { auto: true },
  ],
  // Read once per worker. The API serves the catalogue to signed-in readers only, so a throwaway account reads it.
  novel: [
    async ({ playwright }, provide) => {
      const request = await playwright.request.newContext()
      const reader = newAccount()

      await register(request, reader)
      await signIn(request, reader)
      const novel = await catalogNovel(request)

      await deleteAccount(request)
      await request.dispose()
      await provide(novel)
    },
    { scope: 'worker' },
  ],
})

export { expect } from '@playwright/test'
