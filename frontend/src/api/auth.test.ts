import { describe, expect, it, vi } from 'vitest'
import { authApi } from './auth'
import { jsonResponse } from '../test/helpers'

const payload = { nome: 'Conta Sintética', email: 'entrevista@example.test', senha: 'SenhaLocal123!' }
const user = {
  id: 7, nome: payload.nome, email: payload.email, ativo: true,
  role: 'USER', dataCadastro: '2026-12-28T12:00:00',
}

describe('authApi.register', () => {
  it('aceita apenas criação confirmada em 201 com o usuário esperado', async () => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(jsonResponse(user, 201)))
    await expect(authApi.register(payload)).resolves.toEqual(user)
  })

  it.each([
    ['HTML com 200', new Response('<!doctype html>', { headers: { 'Content-Type': 'text/html' } })],
    ['JSON vazio', new Response('', { status: 201, headers: { 'Content-Type': 'application/json' } })],
    ['JSON malformado', new Response('{', { status: 201, headers: { 'Content-Type': 'application/json' } })],
    ['usuário com 200', jsonResponse(user)],
    ['e-mail divergente', jsonResponse({ ...user, email: 'outro@example.test' }, 201)],
    ['usuário incompleto', jsonResponse({ email: payload.email }, 201)],
  ])('não avança se receber %s', async (_case, response) => {
    vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(response))
    await expect(authApi.register(payload)).rejects.toEqual(expect.objectContaining({ status: 0 }))
  })
})
