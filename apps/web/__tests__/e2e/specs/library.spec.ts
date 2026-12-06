import { expect, test } from '../support/signed-in'

test('one tap adds a novel, cancelling a draft leaves it unshelved and applying files it', async ({ page, novel }) => {
  await page.goto('/novels')
  await expect(page.getByText('Votre bibliothèque est vide')).toBeVisible()
  await page.goto('/explorer?q=' + encodeURIComponent(novel.title))
  await page.getByRole('button', { name: 'Ajouter à ma bibliothèque' }).first().click()
  await expect(page.getByRole('button', { name: 'Sans étagère · Ranger' }).first()).toBeVisible()
  await page.goto('/novels')
  await expect(page.getByRole('link', { name: novel.title + ', par ' + novel.author })).toBeVisible()
  const rail = page.getByRole('navigation', { name: 'Étagères' })

  await expect(rail.getByRole('button', { name: /Sans étagère/ })).toBeVisible()
  await page.getByRole('button', { name: 'Ranger', exact: true }).first().click()
  const picker = page.getByRole('dialog', { name: 'Ranger le roman' })

  await picker.getByRole('button', { name: /Nouvelle/ }).click()
  await picker.getByRole('textbox').fill('Voyages')
  await picker.getByRole('textbox').press('Enter')
  await picker.getByRole('button', { name: 'Annuler' }).click()
  await expect(rail.getByRole('button', { name: /Voyages/ })).toHaveCount(0)
  await page.getByRole('button', { name: 'Ranger', exact: true }).first().click()
  await picker.getByRole('button', { name: /Nouvelle/ }).click()
  await picker.getByRole('textbox').fill('Voyages')
  await picker.getByRole('textbox').press('Enter')
  await picker.getByRole('button', { name: 'Appliquer' }).click()
  await expect(rail.getByRole('button', { name: /Voyages/ })).toBeVisible()
  await expect(rail.getByRole('button', { name: /Sans étagère/ })).toHaveCount(0)
})
