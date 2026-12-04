import type { AutoplayType } from 'embla-carousel-autoplay'
import type { UseEmblaCarouselType } from 'embla-carousel-react'
import { useCallback, useSyncExternalStore } from 'react'

type EmblaApi = UseEmblaCarouselType[1]

const EVENTS = ['select', 'reInit', 'autoplay:play', 'autoplay:stop'] as const

/**
 * The slide in view and whether the banner turns by itself, read from Embla, an external store. Before Embla starts,
 * the banner shows its first slide and plays unless autoplay is off.
 */
export function useCarouselState(embla: EmblaApi, autoplayOnStart: boolean) {
  const subscribe = useCallback(
    (notify: () => void) => {
      for (const event of EVENTS) embla?.on(event, notify)

      return () => {
        for (const event of EVENTS) embla?.off(event, notify)
      }
    },
    [embla],
  )

  const selected = useSyncExternalStore(subscribe, () => embla?.selectedScrollSnap() ?? 0)
  const playing = useSyncExternalStore(subscribe, () => {
    // The plugin is absent when the reader asked for reduced motion, whatever its declared type says.
    const autoplay: AutoplayType | undefined = embla?.plugins().autoplay

    return autoplay === undefined ? autoplayOnStart : autoplay.isPlaying()
  })

  const toggleAutoplay = useCallback(() => {
    const autoplay: AutoplayType | undefined = embla?.plugins().autoplay

    if (autoplay?.isPlaying() === true) autoplay.stop()
    else autoplay?.play()
  }, [embla])

  return { selected, playing, toggleAutoplay }
}
