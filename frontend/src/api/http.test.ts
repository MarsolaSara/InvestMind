import { describe, expect, it, vi } from 'vitest'
import { apiBaseUrl, ApiError, apiRequest } from './http'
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
})
