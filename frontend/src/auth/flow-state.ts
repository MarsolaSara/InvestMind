const TWO_FACTOR_KEY = 'investmind.auth.pending-two-factor'
const CONFIRMATION_EMAIL_KEY = 'investmind.auth.confirmation-email'
const RECOVERY_EMAIL_KEY = 'investmind.auth.recovery-email'
const AUTH_NOTICE_KEY = 'investmind.auth.notice'

export interface PendingTwoFactor {
  challengeId: string
  destination: string
}

function safeDestination(value: unknown) {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')
    ? value
    : '/app'
}

export function storePendingTwoFactor(pending: PendingTwoFactor) {
  globalThis.sessionStorage.setItem(TWO_FACTOR_KEY, JSON.stringify(pending))
}

export function readPendingTwoFactor(): PendingTwoFactor | null {
  try {
    const stored = globalThis.sessionStorage.getItem(TWO_FACTOR_KEY)
    if (!stored) {
      return null
    }

    const parsed = JSON.parse(stored) as Partial<PendingTwoFactor>
    if (typeof parsed.challengeId !== 'string' || !parsed.challengeId) {
      return null
    }

    return {
      challengeId: parsed.challengeId,
      destination: safeDestination(parsed.destination),
    }
  } catch {
    return null
  }
}

export function clearPendingTwoFactor() {
  globalThis.sessionStorage.removeItem(TWO_FACTOR_KEY)
}

function storeEmail(key: string, email: string) {
  globalThis.sessionStorage.setItem(key, email.trim().toLowerCase())
}

function readEmail(key: string) {
  return globalThis.sessionStorage.getItem(key) ?? ''
}

export function storeConfirmationEmail(email: string) {
  storeEmail(CONFIRMATION_EMAIL_KEY, email)
}

export function readConfirmationEmail() {
  return readEmail(CONFIRMATION_EMAIL_KEY)
}

export function clearConfirmationEmail() {
  globalThis.sessionStorage.removeItem(CONFIRMATION_EMAIL_KEY)
}

export function storeRecoveryEmail(email: string) {
  storeEmail(RECOVERY_EMAIL_KEY, email)
}

export function readRecoveryEmail() {
  return readEmail(RECOVERY_EMAIL_KEY)
}

export function clearRecoveryEmail() {
  globalThis.sessionStorage.removeItem(RECOVERY_EMAIL_KEY)
}

export function storeAuthNotice(message: string) {
  globalThis.sessionStorage.setItem(AUTH_NOTICE_KEY, message)
}

export function consumeAuthNotice() {
  const message = globalThis.sessionStorage.getItem(AUTH_NOTICE_KEY)
  globalThis.sessionStorage.removeItem(AUTH_NOTICE_KEY)
  return message
}
