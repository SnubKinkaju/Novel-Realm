import { expect, test } from '../support/signed-in'

test('a reader finds a novel from the explorer and opens its page', async ({ page, novel }) => {
  await page.goto('/')
  await expect(page.getByRole('link', { name: `${novel.title}, par ${novel.author}` }).first()).toBeVisible()

  await page.goto('/explorer')
  await page.getByRole('textbox', { name: 'Rechercher un roman' }).fill(novel.title)
  await expect(page).toHaveURL(/[?&]q=/)

  await page
    .getByRole('link', { name: `${novel.title}, par ${novel.author}` })
    .first()
    .click()
  await expect(page).toHaveURL(new RegExp(`/novels/${String(novel.id)}$`))
  await expect(page.getByRole('heading', { level: 1, name: novel.title })).toBeVisible()
  await expect(page.getByRole('tab', { name: /Chapitres/ })).toHaveAttribute('aria-selected', 'true')
  await expect(page.getByRole('link', { name: new RegExp(novel.chapter.title) })).toBeVisible()
})
