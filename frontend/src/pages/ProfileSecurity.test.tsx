import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, it, vi } from 'vitest'
import App from '../App'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse, noContentResponse } from '../test/helpers'

it('exibe o histórico de acesso do titular sem bloquear as demais configurações', async () => {
  const fetchMock = vi.fn<typeof fetch>((input, options) => {
    const url = String(input)
    if (url.endsWith('/api/auth/sessoes?pagina=0')) return Promise.resolve(jsonResponse({
      sessoes: [{ id: 'sessao-1', criadaEm: '2026-12-07T14:00:00',
        expiraEm: '2026-12-07T16:00:00', ip: '192.0.2.10',
        userAgent: 'Navegador de teste', atual: true }],
      pagina: 0, temProxima: false,
    }))
    if (url.endsWith('/api/auth/sessoes') && options?.method === 'DELETE') {
      return Promise.resolve(noContentResponse())
    }
    if (url.includes('/api/notificacoes/nao-lidas/count')) return Promise.resolve(jsonResponse(0))
    if (url.endsWith('/api/usuarios/42')) return Promise.resolve(jsonResponse({
      id: 42, nome: 'Sara', email: 'sara@example.com', role: 'USER',
      dataCadastro: '2026-01-01T12:00:00',
    }))
    if (url.endsWith('/api/perfil/questionario')) return Promise.resolve(jsonResponse([]))
    if (url.endsWith('/api/perfil/meu-perfil')) return Promise.resolve(jsonResponse({
      erro: 'Perfil não encontrado', mensagem: 'Perfil não encontrado',
    }, 404))
    if (url.endsWith('/api/usuarios/me/historico-login')) return Promise.resolve(jsonResponse([{
      resultado: 'SUCESSO', data: '2026-12-07T14:00:00',
      ip: '192.0.2.10', userAgent: 'Navegador de teste',
    }]))
    throw new Error(`Requisição inesperada: ${url}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  const token = createTestToken()
  storeToken(token)
  window.history.replaceState(null, '', '/app/perfil')
  render(<App />)

  await userEvent.setup().click(await screen.findByRole('button', { name: 'Segurança' }))

  expect(await screen.findByText('Acesso confirmado')).toBeInTheDocument()
  expect(screen.getByText('Endereço: 192.0.2.10')).toBeInTheDocument()
  expect(screen.getByText('Navegador: Navegador de teste')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Alterar senha' })).toBeInTheDocument()
  expect(await screen.findByText('Esta sessão')).toBeInTheDocument()
  expect(fetchMock.mock.calls.some(([input, options]) =>
    String(input).endsWith('/api/usuarios/me/historico-login') &&
    new Headers(options?.headers).get('Authorization') === `Bearer ${token}`,
  )).toBe(true)

  await userEvent.setup().click(screen.getByRole('button', { name: 'Encerrar todas' }))
  await userEvent.setup().click(screen.getByRole('button', { name: 'Confirmar encerramento' }))
  expect(await screen.findByRole('heading', { name: 'Entre na sua conta' })).toBeInTheDocument()
  expect(screen.getByText('Todas as sessões foram encerradas no servidor.')).toBeInTheDocument()
  expect(window.sessionStorage.length).toBe(0)
  expect(fetchMock.mock.calls.some(([input, options]) =>
    String(input).endsWith('/api/auth/sessoes') && options?.method === 'DELETE',
  )).toBe(true)
})
