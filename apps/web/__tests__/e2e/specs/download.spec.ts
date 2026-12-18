import { expect, test } from '@playwright/test'

test('the site opens on the download page of the app', async ({ page }) => {
  await page.goto('/')

  await expect(page.getByRole('heading', { name: 'Novel Realm sur Android' })).toBeVisible()
  // A development stack runs no release, a deployed server one: the page shows either case.
  await expect(
    page
      .getByRole('link', { name: /^Télécharger la version / })
      .or(page.getByText("Aucune version de l'app n'est publiée sur ce serveur.")),
  ).toBeVisible()
})

test('any other path leads to the download page', async ({ page }) => {
  await page.goto('/profil')

  await expect(page).toHaveURL('/')
})
