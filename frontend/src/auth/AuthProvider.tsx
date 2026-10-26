import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { AuthContext } from './auth-context'
import {
  clearStoredToken,
  createSession,
  readStoredSession,
  storeToken,
} from './session'

interface AuthProviderProps {
  children: ReactNode
}

export function AuthProvider({ children }: AuthProviderProps) {
  const [session, setSession] = useState(readStoredSession)

  const signOut = useCallback(() => {
    clearStoredToken()
    setSession(null)
  }, [])

  const authenticate = useCallback((token: string) => {
    const nextSession = createSession(token)
    if (!nextSession) {
      throw new Error('A API retornou uma sessão inválida.')
    }

    storeToken(token)
    setSession(nextSession)
  }, [])

  useEffect(() => {
    if (!session) {
      return undefined
    }

    const remainingTime = session.claims.exp * 1000 - Date.now()
    const timeoutId = window.setTimeout(
      signOut,
      Math.min(remainingTime, 2_147_483_647),
    )

    return () => window.clearTimeout(timeoutId)
  }, [session, signOut])

  const value = useMemo(
    () => ({
      session,
      isAuthenticated: session !== null,
      authenticate,
      signOut,
    }),
    [authenticate, session, signOut],
  )

  return <AuthContext value={value}>{children}</AuthContext>
}
