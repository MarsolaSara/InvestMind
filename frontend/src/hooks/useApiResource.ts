import { useCallback, useEffect, useState } from 'react'
import { ApiError } from '../api/http'
import { useAuth } from '../auth/useAuth'

export function readableError(error: unknown) {
  if (error instanceof ApiError) return error.message
  if (error instanceof Error) return error.message
  return 'Não foi possível concluir a operação.'
}

export function useApiResource<T>(loader: () => Promise<T>) {
  const { signOut } = useAuth()
  const [data, setData] = useState<T | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [revision, setRevision] = useState(0)

  const refresh = useCallback(() => {
    setLoading(true)
    setError(null)
    setRevision((value) => value + 1)
  }, [])

  useEffect(() => {
    let active = true
    loader()
      .then((result) => {
        if (active) setData(result)
      })
      .catch((reason: unknown) => {
        if (!active) return
        if (reason instanceof ApiError && reason.status === 401) signOut()
        setError(readableError(reason))
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [loader, revision, signOut])

  return { data, setData, loading, error, refresh }
}
