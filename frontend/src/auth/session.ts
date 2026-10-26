const TOKEN_STORAGE_KEY = 'investmind.auth.token'

export interface JwtClaims {
  sub: string
  id: number
  role: 'USER' | 'ADMIN'
  tokenVersion?: number
  iat?: number
  exp: number
}

export interface AuthSession {
  token: string
  claims: JwtClaims
}

function decodePayload(token: string): unknown {
  const payload = token.split('.')[1]
  if (!payload) {
    return null
  }

  const normalized = payload.replace(/-/g, '+').replace(/_/g, '/')
  const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=')
  const binary = globalThis.atob(padded)
  const bytes = Uint8Array.from(binary, (character) => character.charCodeAt(0))

  return JSON.parse(new TextDecoder().decode(bytes)) as unknown
}

function isJwtClaims(value: unknown): value is JwtClaims {
  if (typeof value !== 'object' || value === null) {
    return false
  }

  const claims = value as Partial<JwtClaims>
  return (
    typeof claims.sub === 'string' &&
    typeof claims.id === 'number' &&
    (claims.role === 'USER' || claims.role === 'ADMIN') &&
    typeof claims.exp === 'number'
  )
}

export function createSession(token: string): AuthSession | null {
  try {
    const claims = decodePayload(token)
    if (!isJwtClaims(claims) || claims.exp * 1000 <= Date.now()) {
      return null
    }

    return { token, claims }
  } catch {
    return null
  }
}

export function readStoredSession(): AuthSession | null {
  try {
    const token = globalThis.sessionStorage.getItem(TOKEN_STORAGE_KEY)
    if (!token) {
      return null
    }

    const session = createSession(token)
    if (!session) {
      globalThis.sessionStorage.removeItem(TOKEN_STORAGE_KEY)
    }
    return session
  } catch {
    return null
  }
}

export function storeToken(token: string) {
  globalThis.sessionStorage.setItem(TOKEN_STORAGE_KEY, token)
}

export function clearStoredToken() {
  try {
    globalThis.sessionStorage.removeItem(TOKEN_STORAGE_KEY)
  } catch {
    // A sessão em memória ainda é encerrada se o storage estiver indisponível.
  }
}
