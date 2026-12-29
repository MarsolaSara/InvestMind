import { describe, expect, it, vi } from 'vitest'
import { apiBaseUrl, ApiError, apiPageRequest, apiRequest } from './http'
import { jsonResponse, noContentResponse } from '../test/helpers'

describe('apiRequest', () => {
  it('envia JSON, Bearer token e um identificador de correlação', async () => {
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock.mockResolvedValueOnce(jsonResponse({ ok: true }))
    vi.stubGlobal('fetch', fetchMock)

    const result = await apiRequest<{ ok: boolean }, { valor: number }>(
      '/api/recurso',
      {
        method: 'POST',
        body: { valor: 10 },
        token: 'jwt-de-teste',
        idempotencyKey: 'operacao-123',
      },
    )

    expect(result).toEqual({ ok: true })
    expect(fetchMock).toHaveBeenCalledOnce()

    const [url, request] = fetchMock.mock.calls[0]
    const headers = new Headers(request?.headers)
    expect(url).toBe(`${apiBaseUrl}/api/recurso`)
    expect(request?.method).toBe('POST')
    expect(request?.body).toBe(JSON.stringify({ valor: 10 }))
    expect(headers.get('Accept')).toBe('application/json')
    expect(headers.get('Content-Type')).toBe('application/json')
    expect(headers.get('Authorization')).toBe('Bearer jwt-de-teste')
    expect(headers.get('Idempotency-Key')).toBe('operacao-123')
    expect(headers.get('X-Request-ID')).toMatch(/^[A-Za-z0-9._-]{1,100}$/)
  })

  it('converte ErroResponse em ApiError e preserva o request ID da API', async () => {
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock.mockResolvedValueOnce(
      jsonResponse(
        {
          timestamp: '2026-10-26T10:00:00',
          status: 401,
          erro: 'Credenciais inválidas',
          mensagem: 'Email ou senha inválidos',
        },
        401,
        'request-from-api',
      ),
    )
    vi.stubGlobal('fetch', fetchMock)

    const request = apiRequest('/api/auth/login')

    await expect(request).rejects.toEqual(
      expect.objectContaining({
        name: 'ApiError',
        status: 401,
        title: 'Credenciais inválidas',
        message: 'Email ou senha inválidos',
        requestId: 'request-from-api',
      }),
    )
    await request.catch((error: unknown) => {
      expect(error).toBeInstanceOf(ApiError)
    })
  })

  it('aceita respostas 204 sem conteúdo', async () => {
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock.mockResolvedValueOnce(noContentResponse())
    vi.stubGlobal('fetch', fetchMock)

    await expect(
      apiRequest<void, { email: string }>('/api/auth/reenviar', {
        method: 'POST',
        body: { email: 'sara@example.com' },
      }),
    ).resolves.toBeUndefined()
  })

  it.each([
    ['HTML da SPA', new Response('<!doctype html><title>InvestMind</title>', { status: 200, headers: { 'Content-Type': 'text/html', 'X-Request-ID': 'html-spa' } })],
    ['corpo vazio', new Response('', { status: 200, headers: { 'Content-Type': 'application/json', 'X-Request-ID': 'empty-api' } })],
    ['JSON inválido', new Response('{', { status: 200, headers: { 'Content-Type': 'application/json', 'X-Request-ID': 'invalid-json' } })],
  ])('rejeita %s como sucesso da API', async (_case, response) => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(response))
    await expect(apiRequest('/api/usuarios')).rejects.toEqual(expect.objectContaining({
      name: 'ApiError', status: 0, title: 'Resposta da API não confirmada',
    }))
  })

  it('preserva o tempo de espera do servidor ao responder 429', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(new Response(
      JSON.stringify({ status: 429, erro: 'Limite', mensagem: 'Aguarde' }),
      { status: 429, headers: { 'Content-Type': 'application/json', 'Retry-After': '3600' } },
    )))
    await expect(apiRequest('/api/usuarios')).rejects.toEqual(expect.objectContaining({
      status: 429, retryAfterSeconds: 3600,
    }))
  })

  it('identifica falhas não padronizadas do proxy como API indisponível', async () => {
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock.mockResolvedValueOnce(
      new Response('proxy unavailable', { status: 503 }),
    )
    vi.stubGlobal('fetch', fetchMock)

    await expect(apiRequest('/api/auth/login')).rejects.toEqual(
      expect.objectContaining({
        name: 'ApiError',
        status: 503,
        title: 'API indisponível',
        message: 'O serviço não respondeu corretamente. Tente novamente em instantes.',
      }),
    )
  })
})

describe('apiPageRequest', () => {
  function pageResponse(items: unknown[], headers: Record<string, string> = {}) {
    return new Response(JSON.stringify(items), {
      headers: {
        'Content-Type': 'application/json',
        'X-Request-ID': 'page-request-id',
        'X-Page-Number': '1',
        'X-Page-Size': '25',
        'X-Has-Next': 'false',
        ...headers,
      },
    })
  }

  it('usa o mesmo Bearer e interpreta a página sem inventar contagem total', async () => {
    const items = Array.from({ length: 25 }, (_, id) => ({ id }))
    const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(pageResponse(items, { 'X-Has-Next': 'true' }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(apiPageRequest<{ id: number }>('/api/lista?pagina=1&tamanho=25', 'jwt-de-teste', 1, 25))
      .resolves.toEqual({ items, pagina: 1, tamanho: 25, temProxima: true })
    expect(new Headers(fetchMock.mock.calls[0][1]?.headers).get('Authorization')).toBe('Bearer jwt-de-teste')
  })

  it.each([
    ['headers ausentes', new Response('[]', { headers: { 'Content-Type': 'application/json', 'X-Request-ID': 'page-request-id' } }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['página errada', pageResponse([{ id: 7 }], { 'X-Page-Number': '0' }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['tamanho errado', pageResponse([{ id: 7 }], { 'X-Page-Size': '50' }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['próxima página ambígua', pageResponse([{ id: 7 }], { 'X-Has-Next': 'maybe' }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['array vazio com próxima página', pageResponse([], { 'X-Has-Next': 'true' }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['página incompleta com próxima página', pageResponse([{ id: 7 }], { 'X-Has-Next': 'true' }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['corpo não é um array', new Response(JSON.stringify({ items: [] }), { headers: {
      'Content-Type': 'application/json', 'X-Request-ID': 'page-request-id', 'X-Page-Number': '1', 'X-Page-Size': '25', 'X-Has-Next': 'false',
    } }), 'A API não confirmou a paginação da lista. Tente novamente.'],
    ['corpo JSON truncado', new Response('[{"id":', { headers: {
      'Content-Type': 'application/json', 'X-Request-ID': 'page-request-id', 'X-Page-Number': '1', 'X-Page-Size': '25', 'X-Has-Next': 'false',
    } }), 'O servidor não confirmou o resultado da operação.'],
  ])('rejeita %s mesmo com HTTP 200', async (_cenario, response, expectedMessage) => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(response))
    await expect(apiPageRequest('/api/lista?pagina=1&tamanho=25', 'jwt-de-teste', 1, 25))
      .rejects.toEqual(expect.objectContaining({
        name: 'ApiError', status: 0, requestId: 'page-request-id',
        message: expectedMessage,
      }))
  })

  it('preserva a falha de autenticação do fluxo HTTP comum', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse({
      status: 401, erro: 'Sessão expirada', mensagem: 'Entre novamente',
    }, 401)))
    await expect(apiPageRequest('/api/lista?pagina=0&tamanho=25', 'jwt-de-teste', 0, 25))
      .rejects.toEqual(expect.objectContaining({ status: 401, message: 'Entre novamente' }))
  })
})
