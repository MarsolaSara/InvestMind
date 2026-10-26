import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import App from './App'
import { apiBaseUrl } from './api/http'
import { storeToken } from './auth/session'
import {
  createTestToken,
  jsonResponse,
  noContentResponse,
} from './test/helpers'

function openRoute(path: string) {
  window.history.replaceState(null, '', path)
}

describe('fluxo público de autenticação', () => {
  it('redireciona uma rota protegida para o login', async () => {
    openRoute('/app')
    render(<App />)

    expect(
      await screen.findByRole('heading', { name: 'Entre na sua conta' }),
    ).toBeInTheDocument()
    expect(window.location.pathname).toBe('/entrar')
  })

  it('restaura e encerra a sessão da aba', async () => {
    const user = userEvent.setup()
    storeToken(createTestToken())
    openRoute('/app')
    render(<App />)

    expect(
      await screen.findByRole('heading', {
        name: 'Seu acesso seguro está pronto.',
      }),
    ).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Sair' }))

    expect(
      await screen.findByRole('heading', { name: 'Entre na sua conta' }),
    ).toBeInTheDocument()
    expect(screen.getByText('Sessão encerrada com segurança.')).toBeInTheDocument()
    expect(window.sessionStorage.length).toBe(0)
  })

  it('conclui login e 2FA antes de liberar a área protegida', async () => {
    const user = userEvent.setup()
    const token = createTestToken()
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock
      .mockResolvedValueOnce(
        jsonResponse({
          twoFactorRequired: true,
          desafioId: 'challenge-123',
          mensagem: 'Código de segurança enviado para seu e-mail',
        }),
      )
      .mockResolvedValueOnce(jsonResponse({ token }))
    vi.stubGlobal('fetch', fetchMock)
    openRoute('/entrar')
    render(<App />)

    await user.type(screen.getByLabelText('E-mail'), 'SARA@EXAMPLE.COM')
    await user.type(screen.getByLabelText('Senha'), 'SenhaSegura123')
    await user.click(
      screen.getByRole('button', { name: 'Continuar com segurança' }),
    )

    expect(
      await screen.findByRole('heading', { name: 'Confirme que é você' }),
    ).toBeInTheDocument()
    expect(
      screen.getByText('Código de segurança enviado para seu e-mail'),
    ).toBeInTheDocument()

    await user.type(screen.getByLabelText('Código de segurança'), '654321')
    await user.click(screen.getByRole('button', { name: 'Confirmar e entrar' }))

    expect(
      await screen.findByRole('heading', {
        name: 'Seu acesso seguro está pronto.',
      }),
    ).toBeInTheDocument()
    expect(window.location.pathname).toBe('/app')
    expect(screen.getAllByText('sara@example.com').length).toBeGreaterThan(0)

    expect(fetchMock).toHaveBeenCalledTimes(2)
    expect(fetchMock.mock.calls[0][0]).toBe(
      `${apiBaseUrl}/api/auth/login`,
    )
    expect(JSON.parse(String(fetchMock.mock.calls[0][1]?.body))).toEqual({
      email: 'sara@example.com',
      senha: 'SenhaSegura123',
    })
    expect(JSON.parse(String(fetchMock.mock.calls[1][1]?.body))).toEqual({
      desafioId: 'challenge-123',
      codigo: '654321',
    })
  })

  it('cadastra e confirma o e-mail com o código recebido', async () => {
    const user = userEvent.setup()
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock
      .mockResolvedValueOnce(
        jsonResponse(
          {
            id: 42,
            nome: 'Sara',
            email: 'sara@example.com',
            ativo: true,
            role: 'USER',
            dataCadastro: '2026-10-26T10:00:00',
          },
          201,
        ),
      )
      .mockResolvedValueOnce(noContentResponse())
    vi.stubGlobal('fetch', fetchMock)
    openRoute('/cadastro')
    render(<App />)

    await user.type(screen.getByLabelText('Nome'), 'Sara')
    await user.type(screen.getByLabelText('E-mail'), 'SARA@EXAMPLE.COM')
    await user.type(screen.getByLabelText('Senha'), 'SenhaSegura123')
    await user.type(
      screen.getByLabelText('Confirmar senha'),
      'SenhaSegura123',
    )
    await user.click(
      screen.getByRole('button', { name: 'Criar conta com segurança' }),
    )

    expect(
      await screen.findByRole('heading', { name: 'Confirme seu e-mail' }),
    ).toBeInTheDocument()
    expect(screen.getByLabelText('E-mail cadastrado')).toHaveValue(
      'sara@example.com',
    )

    await user.type(screen.getByLabelText('Código de confirmação'), '123456')
    await user.click(screen.getByRole('button', { name: 'Confirmar e-mail' }))

    expect(
      await screen.findByRole('heading', { name: 'E-mail confirmado' }),
    ).toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledTimes(2)
    expect(JSON.parse(String(fetchMock.mock.calls[1][1]?.body))).toEqual({
      email: 'sara@example.com',
      codigo: '123456',
    })
  })

  it('solicita o código e redefine a senha sem revelar o cadastro', async () => {
    const user = userEvent.setup()
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock
      .mockResolvedValueOnce(noContentResponse())
      .mockResolvedValueOnce(noContentResponse())
    vi.stubGlobal('fetch', fetchMock)
    openRoute('/recuperar-senha')
    render(<App />)

    await user.type(screen.getByLabelText('E-mail'), 'sara@example.com')
    await user.click(
      screen.getByRole('button', { name: 'Enviar código de recuperação' }),
    )

    expect(
      await screen.findByRole('heading', { name: 'Defina uma nova senha' }),
    ).toBeInTheDocument()
    expect(
      screen.getByText(
        'Se o e-mail estiver cadastrado e ativo, o código foi enviado.',
      ),
    ).toBeInTheDocument()

    await user.type(screen.getByLabelText('Código de recuperação'), '987654')
    await user.type(screen.getByLabelText('Nova senha'), 'SenhaNova123')
    await user.type(
      screen.getByLabelText('Confirmar nova senha'),
      'SenhaNova123',
    )
    await user.click(screen.getByRole('button', { name: 'Salvar nova senha' }))

    expect(
      await screen.findByRole('heading', { name: 'Entre na sua conta' }),
    ).toBeInTheDocument()
    expect(
      screen.getByText(
        'Senha redefinida. Entre novamente para receber seu 2FA.',
      ),
    ).toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('mostra o erro seguro da API com a referência da requisição', async () => {
    const user = userEvent.setup()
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
        'login-request-id',
      ),
    )
    vi.stubGlobal('fetch', fetchMock)
    openRoute('/entrar')
    render(<App />)

    await user.type(screen.getByLabelText('E-mail'), 'sara@example.com')
    await user.type(screen.getByLabelText('Senha'), 'senha-incorreta')
    await user.click(
      screen.getByRole('button', { name: 'Continuar com segurança' }),
    )

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(
        'Email ou senha inválidos',
      )
    })
    expect(screen.getByRole('alert')).toHaveTextContent('login-request-id')
  })
})
