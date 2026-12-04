import { describe, expect, it } from 'vitest'
import { splitParagraphs } from '@/features/reading/reader/text/lib/chapter-text.helpers'

const texts = (content: string) => splitParagraphs(content).map((paragraph) => paragraph.text)

describe('splitParagraphs', () => {
  it('cuts on blank lines when the text has them', () => {
    expect(texts('Un.\nSuite.\n\n  Deux.  \n\n\nTrois.')).toEqual(['Un.\nSuite.', 'Deux.', 'Trois.'])
  })

  it('cuts on line breaks when the text has no blank line', () => {
    expect(texts('Un.\nDeux.\nTrois.')).toEqual(['Un.', 'Deux.', 'Trois.'])
  })

  it('gives each paragraph its position as identity, so that repeated lines stay apart', () => {
    expect(splitParagraphs('***\n\n***').map((paragraph) => paragraph.id)).toEqual(['paragraph-0', 'paragraph-1'])
  })
})
