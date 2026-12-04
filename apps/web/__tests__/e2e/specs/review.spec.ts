import { expect, test } from '../support/signed-in'

test('a reader publishes a review of a novel, then deletes it', async ({ page, novel, account }) => {
  const body = `Relu avec plaisir (${account.pseudo}).`

  await page.goto(`/novels/${String(novel.id)}`)
  await page.getByRole('tab', { name: /Avis/ }).click()
  await expect(page).toHaveURL(/[?&]tab=avis/)

  await page.getByRole('radio', { name: '4 étoiles' }).click()
  await page.getByRole('textbox', { name: 'Votre commentaire' }).fill(body)
  await page.getByRole('button', { name: "Publier l'avis" }).click()

  await expect(page.getByText(body)).toBeVisible()
  await expect(page.getByRole('button', { name: 'Modifier' })).toBeVisible()

  await page.reload()
  await expect(page.getByText(body)).toBeVisible()

  await page.getByRole('button', { name: 'Supprimer' }).click()
  await expect(page.getByText(body)).toBeHidden()
  await expect(page.getByRole('button', { name: "Publier l'avis" })).toBeVisible()
})
