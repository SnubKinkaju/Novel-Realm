import { expect, test } from '../support/signed-in'

test('a reader opens a chapter from the novel page and marks it read', async ({ page, novel }) => {
  await page.goto(`/novels/${String(novel.id)}`)
  await page
    .getByRole('link', { name: new RegExp(novel.chapter.title) })
    .first()
    .click()

  await expect(page).toHaveURL(new RegExp(`/novels/${String(novel.id)}/chapters/${String(novel.chapter.id)}$`))
  await expect(page.getByRole('heading', { level: 1 })).toContainText(novel.chapter.title)

  await page.getByRole('button', { name: 'Marquer comme lu' }).click()
  await expect(page.getByRole('button', { name: 'Marqué comme lu' })).toHaveAttribute('aria-pressed', 'true')

  await page.reload()
  await expect(page.getByRole('button', { name: 'Marqué comme lu' })).toHaveAttribute('aria-pressed', 'true')

  await page.getByRole('link', { name: 'Retour au roman' }).click()
  await expect(page).toHaveURL(new RegExp(`/novels/${String(novel.id)}$`))
})
