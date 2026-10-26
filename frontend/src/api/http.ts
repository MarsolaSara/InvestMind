export interface ErroResponse {
  timestamp: string
  status: number
  erro: string
  mensagem: string
}

type HttpMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

interface ApiRequestOptions<TBody> {
  method?: HttpMethod
  body?: TBody
  token?: string | null
  signal?: AbortSignal
}

interface ApiErrorDetails {
  status: number
  title: string
  message: string
  requestId: string
}

export class ApiError extends Error {
  readonly status: number
  readonly title: string
  readonly requestId: string

  constructor(details: ApiErrorDetails) {
    super(details.message)
    this.name = 'ApiError'
    this.status = details.status
    this.title = details.title
    this.requestId = details.requestId
  }
}

export const apiBaseUrl = (
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080'
).replace(/\/+$/, '')

function createRequestId() {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID()
  }

  return `${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function isErroResponse(value: unknown): value is ErroResponse {
  if (typeof value !== 'object' || value === null) {
    return false
  }

  const error = value as Partial<ErroResponse>
  return (
    typeof error.status === 'number' &&
    typeof error.erro === 'string' &&
    typeof error.mensagem === 'string'
  )
}

function parseJson(text: string): unknown {
  try {
    return JSON.parse(text) as unknown
  } catch {
    return null
  }
}

export async function apiRequest<TResponse, TBody = never>(
  path: string,
  options: ApiRequestOptions<TBody> = {},
): Promise<TResponse> {
  const requestId = createRequestId()
  const headers = new Headers({
    Accept: 'application/json',
    'X-Request-ID': requestId,
  })

  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json')
  }
  if (options.token) {
    headers.set('Authorization', `Bearer ${options.token}`)
  }

  let response: Response

  try {
    response = await fetch(`${apiBaseUrl}/${path.replace(/^\//, '')}`, {
      method: options.method ?? 'GET',
      headers,
      body:
        options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: options.signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw new ApiError({
        status: 0,
        title: 'Tempo de conexão excedido',
        message: 'A API demorou para responder. Tente novamente.',
        requestId,
      })
    }

    throw new ApiError({
      status: 0,
      title: 'API indisponível',
      message: 'Não foi possível conectar à API InvestMind.',
      requestId,
    })
  }

  const responseRequestId = response.headers.get('X-Request-ID') ?? requestId
  const responseText = await response.text()
  const payload = responseText ? parseJson(responseText) : undefined

  if (!response.ok) {
    const error = isErroResponse(payload) ? payload : null

    throw new ApiError({
      status: response.status,
      title: error?.erro ?? 'Não foi possível concluir a operação',
      message:
        error?.mensagem ??
        'A API retornou uma resposta inesperada. Tente novamente.',
      requestId: responseRequestId,
    })
  }

  return payload as TResponse
}
