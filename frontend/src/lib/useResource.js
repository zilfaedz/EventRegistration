import { useEffect, useState } from 'react'
import { api } from './api'

export function useResource(path, request = api) {
  const [resource, setResource] = useState(null)
  const [attempt, setAttempt] = useState(0)
  const current = resource?.path === path && resource?.attempt === attempt ? resource : null

  useEffect(() => {
    if (!path) return undefined
    const controller = new AbortController()
    request(path, { signal: controller.signal }).then(
      (data) => {
        if (!controller.signal.aborted) setResource({ path, attempt, data })
      },
      (error) => {
        if (!controller.signal.aborted) setResource({ path, attempt, error })
      },
    )
    return () => controller.abort()
  }, [path, request, attempt])

  return { ...current, loading: Boolean(path && !current), retry: () => setAttempt((value) => value + 1) }
}
