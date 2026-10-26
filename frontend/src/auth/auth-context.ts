import { createContext } from 'react'
import type { AuthSession } from './session'

export interface AuthContextValue {
  session: AuthSession | null
  isAuthenticated: boolean
  authenticate: (token: string) => void
  signOut: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
