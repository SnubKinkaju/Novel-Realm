import { expect, test } from '../support/signed-in'

const ADD_LABEL = 'Ajouter à ma bibliothèque'

test('a reader adds a novel to the library from its poster and finds it on the shelf board', async ({ page, novel }) => {
  await page.goto('/novels')
  await expect(page.getByText('Votre bibliothèque est vide')).toBeVisible()

  await page.goto(`/explorer?q=${encodeURIComponent(novel.title)}`)
  await page.getByRole('button', { name: ADD_LABEL }).first().click()
  await page.getByRole('menu').getByRole('button', { name: ADD_LABEL }).click()
  await expect(page.getByRole('menu').getByText('Dans ma bibliothèque')).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('button', { name: 'Dans ma bibliothèque — gérer' }).first()).toBeVisible()

  await page.goto('/novels')
  await expect(page.getByRole('link', { name: `${novel.title}, par ${novel.author}` })).toBeVisible()
  await expect(page.getByText('Votre bibliothèque est vide')).toBeHidden()
})
