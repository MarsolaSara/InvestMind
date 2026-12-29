import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'
import { PersonalDataExportPanel } from './PersonalDataExportPanel'

function renderPanel() {
  const token = createTestToken()
  storeToken(token)
  render(<MemoryRouter><AuthProvider><PersonalDataExportPanel /></AuthProvider></MemoryRouter>)
  return token
}

it('baixa o arquivo somente após resposta autenticada e não persiste o conteúdo', async () => {
  const user = userEvent.setup()
  const fetchMock = vi.fn<typeof fetch>().mockResolvedValue(jsonResponse({
    formato: 'investmind-exportacao-pessoal', versao: 1,
    usuario: [{ email: 'teste@example.test' }], exportacaoConcluida: true,
  }))
  vi.stubGlobal('fetch', fetchMock)
  const createUrl = vi.fn().mockReturnValue('blob:exportacao-teste')
  vi.stubGlobal('URL', class extends URL {
    static createObjectURL = createUrl
    static revokeObjectURL = vi.fn()
  })
  const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined)
  const token = renderPanel()

  await user.click(screen.getByRole('button', { name: 'Baixar arquivo JSON' }))

  await waitFor(() => expect(createUrl).toHaveBeenCalledOnce())
  expect(click).toHaveBeenCalledOnce()
  expect(fetchMock.mock.calls[0][0]).toContain('/api/usuarios/me/exportacao')
  expect(new Headers(fetchMock.mock.calls[0][1]?.headers).get('Authorization')).toBe(`Bearer ${token}`)
  expect(window.localStorage.length).toBe(0)
  expect(screen.getByRole('button', { name: 'Baixar arquivo JSON' })).toBeEnabled()
})

it.each([
  ['JSON truncado', '{"formato":"investmind-exportacao-pessoal","versao":1,"usuario":['],
  ['JSON fechado sem marcador', '{"formato":"investmind-exportacao-pessoal","versao":1,"usuario":[]}'],
  ['marcador cortado', '{"formato":"investmind-exportacao-pessoal","versao":1,"usuario":[],"exportacaoConcluida":tru'],
])('não baixa %s recebido com HTTP 200', async (_cenario, body) => {
  const user = userEvent.setup()
  vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(new Response(body, { status: 200 })))
  const createUrl = vi.fn()
  vi.stubGlobal('URL', class extends URL { static createObjectURL = createUrl })
  const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined)
  renderPanel()

  await user.click(screen.getByRole('button', { name: 'Baixar arquivo JSON' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('arquivo de exportação está incompleto')
  expect(createUrl).not.toHaveBeenCalled()
  expect(click).not.toHaveBeenCalled()
  expect(window.sessionStorage.length).toBeGreaterThan(0)
})

it('não baixa quando a leitura do corpo falha após HTTP 200', async () => {
  const user = userEvent.setup()
  const response = jsonResponse({ formato: 'investmind-exportacao-pessoal', versao: 1, exportacaoConcluida: true })
  vi.spyOn(response, 'blob').mockRejectedValueOnce(new TypeError('conexão interrompida'))
  vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockResolvedValue(response))
  const createUrl = vi.fn()
  vi.stubGlobal('URL', class extends URL { static createObjectURL = createUrl })
  const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined)
  renderPanel()

  await user.click(screen.getByRole('button', { name: 'Baixar arquivo JSON' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('conexão foi interrompida')
  expect(createUrl).not.toHaveBeenCalled()
  expect(click).not.toHaveBeenCalled()
})

it('não baixa arquivo nem apaga a sessão se o servidor falhar', async () => {
  const user = userEvent.setup()
  vi.stubGlobal('fetch', vi.fn<typeof fetch>().mockRejectedValue(new TypeError('offline')))
  const createUrl = vi.fn()
  vi.stubGlobal('URL', class extends URL { static createObjectURL = createUrl })
  renderPanel()

  await user.click(screen.getByRole('button', { name: 'Baixar arquivo JSON' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível conectar à API')
  expect(createUrl).not.toHaveBeenCalled()
  expect(window.sessionStorage.length).toBeGreaterThan(0)
})
