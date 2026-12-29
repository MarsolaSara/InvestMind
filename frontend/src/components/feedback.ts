import { ApiError } from '../api/http'

export interface Feedback {
  kind: 'error' | 'success' | 'info'
  message: string
  title?: string
  requestId?: string
}

export function feedbackFromError(error: unknown): Feedback {
  if (error instanceof ApiError) {
    const wait = error.retryAfterSeconds
    const duration = wait === null ? '' : wait >= 60
      ? ` Aguarde ${Math.ceil(wait / 60)} minuto(s) antes de tentar novamente.`
      : ` Aguarde ${wait} segundo(s) antes de tentar novamente.`
    return {
      kind: 'error',
      title: error.title,
      message: error.message + duration,
      requestId: error.requestId,
    }
  }

  return {
    kind: 'error',
    title: 'Não foi possível concluir a operação',
    message: error instanceof Error ? error.message : 'Tente novamente.',
  }
}
