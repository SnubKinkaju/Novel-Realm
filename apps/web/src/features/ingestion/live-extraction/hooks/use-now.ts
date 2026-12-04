import { useEffect, useState } from 'react'

/** The current time, moving on every `tickMs` while the component is mounted. */
export function useNow(tickMs: number): number {
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    const timer = window.setInterval(() => {
      setNow(Date.now())
    }, tickMs)

    return () => {
      window.clearInterval(timer)
    }
  }, [tickMs])

  return now
}
