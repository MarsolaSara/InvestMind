import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse, noContentResponse } from '../test/helpers'
import { SessionManagementPanel } from './SessionManagementPanel'

const current = {
  id: 'atual', criadaEm: '2026-12-07T14:00:00', expiraEm: '2026-12-07T16:00:00',
  ip: '192.0.2.10', userAgent: 'Este navegador', atual: true,
}
const remote = {
  ...current, id: 'remota', ip: '192.0.2.20', userAgent: 'Outro navegador', atual: false,
}

function renderPanel(token: string) {
  storeToken(token)
  render(<MemoryRouter><AuthProvider><SessionManagementPanel /></AuthProvider></MemoryRouter>)
}

it('revoga apenas o acesso selecionado e atualiza a lista sem sair', async () => {
  const user = userEvent.setup()
  const token = createTestToken()
  let sessions = [current, remote]
  const fetchMock = vi.fn<typeof fetch>((input, options) => {
    const url = String(input)
    if (url.endsWith('/api/auth/sessoes?pagina=0')) {
      return Promise.resolve(jsonResponse({ sessoes: sessions, pagina: 0, temProxima: false }))
    }
    if (url.endsWith('/api/auth/sessoes/remota') && options?.method === 'DELETE') {
      sessions = [current]
      return Promise.resolve(noContentResponse())
    }
    throw new Error(`Requisição inesperada: ${url}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  renderPanel(token)

  await screen.findByText('Outro acesso')
  await user.click(screen.getAllByRole('button', { name: 'Encerrar' })[1])

  await waitFor(() => expect(screen.queryByText('Outro acesso')).not.toBeInTheDocument())
  expect(screen.getByText('Esta sessão')).toBeInTheDocument()
  expect(window.sessionStorage.length).toBeGreaterThan(0)
  expect(fetchMock.mock.calls.some(([input, options]) =>
    String(input).endsWith('/api/auth/sessoes/remota') && options?.method === 'DELETE' &&
    new Headers(options.headers).get('Authorization') === `Bearer ${token}`,
  )).toBe(true)
})

it('preserva a sessão local e mostra o erro quando não confirma revogação', async () => {
  const user = userEvent.setup()
  const fetchMock = vi.fn<typeof fetch>((input, options) => {
    if (String(input).endsWith('/api/auth/sessoes?pagina=0')) {
      return Promise.resolve(jsonResponse({ sessoes: [current], pagina: 0, temProxima: false }))
    }
    if (options?.method === 'DELETE') return Promise.reject(new TypeError('rede indisponível'))
    throw new Error(`Requisição inesperada: ${input}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  renderPanel(createTestToken())

  await screen.findByText('Esta sessão')
  await user.click(screen.getByRole('button', { name: 'Encerrar' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível conectar à API')
  expect(screen.getByText('Esta sessão')).toBeInTheDocument()
  expect(window.sessionStorage.length).toBeGreaterThan(0)

  await user.click(screen.getByRole('button', { name: 'Encerrar todas' }))
  await user.click(screen.getByRole('button', { name: 'Confirmar encerramento' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível conectar à API')
  expect(screen.getByText('Esta sessão')).toBeInTheDocument()
  expect(window.sessionStorage.length).toBeGreaterThan(0)
})
