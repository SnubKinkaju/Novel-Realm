import { expect, test } from '@playwright/test'
import { deleteAccount, newAccount, register } from '../support/stack-api'

test('a reader signs in with the form, lands on the library and signs out', async ({ page, context }) => {
  const account = newAccount()

  await register(context.request, account)
  await page.goto('/novels')
  await expect(page).toHaveURL(/\/login$/)

  await page.getByLabel('Email').fill(account.email)
  await page.getByLabel('Mot de passe').fill(account.password)
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click()

  await expect(page).toHaveURL(/\/novels$/)
  await expect(page.getByRole('heading', { level: 1, name: 'Ma bibliothèque' })).toBeVisible()

  await page.getByRole('button', { name: new RegExp(account.pseudo) }).click()
  await page.getByRole('button', { name: 'Se déconnecter' }).click()
  await expect(page).toHaveURL(/\/login$/)

  await page.getByLabel('Email').fill(account.email)
  await page.getByLabel('Mot de passe').fill(account.password)
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click()
  await expect(page).toHaveURL(/\/novels$/)
  await deleteAccount(context.request)
})

test('a wrong password keeps the visitor on the sign-in page', async ({ page }) => {
  await page.goto('/login')
  await page.getByLabel('Email').fill('nobody@example.test')
  await page.getByLabel('Mot de passe').fill('not-the-password')
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click()

  await expect(page.getByText('Email ou mot de passe incorrect')).toBeVisible()
  await expect(page).toHaveURL(/\/login$/)
})
