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
  idempotencyKey?: string
}

interface ApiErrorDetails {
  status: number
  title: string
  message: string
  requestId: string
  retryAfterSeconds?: number | null
}

export class ApiError extends Error {
  readonly status: number
  readonly title: string
  readonly requestId: string
  readonly retryAfterSeconds: number | null

  constructor(details: ApiErrorDetails) {
    super(details.message)
    this.name = 'ApiError'
    this.status = details.status
    this.title = details.title
    this.requestId = details.requestId
    this.retryAfterSeconds = details.retryAfterSeconds ?? null
  }
}

export const apiBaseUrl = (
  import.meta.env.VITE_API_URL ?? ''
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

function jsonContentType(headers: Headers) {
  const type = headers.get('Content-Type')?.split(';')[0].trim().toLowerCase()
  return type === 'application/json' || (type?.startsWith('application/') && type.endsWith('+json'))
}

function retryAfterSeconds(headers: Headers) {
  const value = headers.get('Retry-After')
  return value && /^\d+$/.test(value) ? Number(value) : null
}

async function requestWithHeaders<TResponse, TBody = unknown>(
  path: string,
  options: ApiRequestOptions<TBody> = {},
): Promise<{ data: TResponse; headers: Headers; requestId: string; status: number }> {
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
  if (options.idempotencyKey) {
    headers.set('Idempotency-Key', options.idempotencyKey)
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
    const unavailable = response.status >= 500 && !error

    throw new ApiError({
      status: response.status,
      title: error?.erro ?? (unavailable ? 'API indisponível' : 'Não foi possível concluir a operação'),
      message:
        error?.mensagem ??
        (unavailable
          ? 'O serviço não respondeu corretamente. Tente novamente em instantes.'
          : 'A API retornou uma resposta inesperada. Tente novamente.'),
      requestId: responseRequestId,
      retryAfterSeconds: response.status === 429 ? retryAfterSeconds(response.headers) : null,
    })
  }

  if (response.status !== 204 && response.status !== 205
    && (!responseText || !jsonContentType(response.headers) || payload === null)) {
    throw new ApiError({
      status: 0,
      title: 'Resposta da API não confirmada',
      message: 'O servidor não confirmou o resultado da operação.',
      requestId: responseRequestId,
    })
  }

  return { data: payload as TResponse, headers: response.headers, requestId: responseRequestId, status: response.status }
}

export async function apiRequest<TResponse, TBody = unknown>(
  path: string,
  options: ApiRequestOptions<TBody> = {},
): Promise<TResponse> {
  return (await requestWithHeaders<TResponse, TBody>(path, options)).data
}

export async function apiCreatedRequest<TResponse, TBody>(
  path: string,
  body: TBody,
  valid: (value: unknown) => value is TResponse,
): Promise<TResponse> {
  const { data, requestId, status } = await requestWithHeaders<unknown, TBody>(path, {
    method: 'POST', body,
  })
  if (status !== 201 || !valid(data)) {
    throw new ApiError({
      status: 0,
      title: 'Cadastro não confirmado',
      message: 'A API não confirmou a criação da conta.',
      requestId,
    })
  }
  return data
}

export interface PagedResult<T> {
  items: T[]
  pagina: number
  tamanho: number
  temProxima: boolean
}

export async function apiPageRequest<T>(
  path: string,
  token: string,
  pagina: number,
  tamanho: number,
): Promise<PagedResult<T>> {
  const { data, headers, requestId } = await requestWithHeaders<T[]>(path, { token })
  const numero = headers.get('X-Page-Number')
  const limite = headers.get('X-Page-Size')
  const proxima = headers.get('X-Has-Next')

  if (!Array.isArray(data) || numero !== String(pagina) || limite !== String(tamanho)
    || (proxima !== 'true' && proxima !== 'false')
    || (proxima === 'true' && data.length !== tamanho) || data.length > tamanho) {
    throw new ApiError({
      status: 0,
      title: 'Resposta paginada inválida',
      message: 'A API não confirmou a paginação da lista. Tente novamente.',
      requestId,
    })
  }

  return { items: data, pagina, tamanho, temProxima: proxima === 'true' }
}

export async function apiDownload(path: string, token: string): Promise<Blob> {
  const requestId = createRequestId()
  let response: Response

  try {
    response = await fetch(`${apiBaseUrl}/${path.replace(/^\//, '')}`, {
      headers: {
        Accept: 'application/json',
        Authorization: `Bearer ${token}`,
        'X-Request-ID': requestId,
      },
    })
  } catch {
    throw new ApiError({
      status: 0,
      title: 'API indisponível',
      message: 'Não foi possível conectar à API InvestMind.',
      requestId,
    })
  }

  if (!response.ok) {
    const payload = parseJson(await response.text())
    const error = isErroResponse(payload) ? payload : null
    throw new ApiError({
      status: response.status,
      title: error?.erro ?? 'Não foi possível baixar os dados',
      message: error?.mensagem ?? 'A exportação não pôde ser concluída. Tente novamente.',
      requestId: response.headers.get('X-Request-ID') ?? requestId,
    })
  }

  // A exportação é o único download atual. Conferir apenas prefixo e rodapé
  // evita transformar todo o JSON financeiro em uma segunda cópia na memória.
  // O rodapé só é escrito depois de todas as consultas terem terminado.
  try {
    const file = await response.blob()
    const [start, end] = await Promise.all([
      file.slice(0, 80).text(),
      file.slice(-80).text(),
    ])
    if (
      start.startsWith('{"formato":"investmind-exportacao-pessoal","versao":1,') &&
      end.endsWith(',"exportacaoConcluida":true}')
    ) {
      return file
    }
  } catch {
    // Uma falha ao consumir o corpo também pode ocorrer após um HTTP 200.
  }

  throw new ApiError({
    status: 0,
    title: 'Exportação incompleta',
    message: 'O arquivo de exportação está incompleto ou a conexão foi interrompida. Tente novamente.',
    requestId: response.headers.get('X-Request-ID') ?? requestId,
  })
}
