import { ApiError } from '../api/http'

export interface Feedback {
  kind: 'error' | 'success' | 'info'
  message: string
  title?: string
  requestId?: string
}

export function feedbackFromError(error: unknown): Feedback {
  if (error instanceof ApiError) {
    return {
      kind: 'error',
      title: error.title,
      message: error.message,
      requestId: error.requestId,
    }
  }

  return {
    kind: 'error',
    title: 'Não foi possível concluir a operação',
    message: error instanceof Error ? error.message : 'Tente novamente.',
  }
}
