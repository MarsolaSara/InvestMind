import { render, screen, waitFor, within } from '@testing-library/react'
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

function dashboardResponse(url: string) {
  if (url.endsWith('/api/auth/logout')) {
    return noContentResponse()
  }
  if (url.includes('/api/notificacoes/nao-lidas/count')) {
    return jsonResponse(0)
  }
  if (url.includes('/api/dashboard')) {
    return jsonResponse({
      perfil: null,
      patrimonioTotal: 0,
      valorInvestido: 0,
      lucroTotal: 0,
      lucroRealizado: 0,
      lucroNaoRealizado: 0,
      rentabilidadePercentual: 0,
      rentabilidadeCalculavel: false,
      quantidadeAtivos: 0,
      receitasMes: 0,
      despesasMes: 0,
      aportesMes: 0,
      resgatesMes: 0,
      saldoLivreMes: 0,
      metasAtivas: 0,
      metasConcluidas: 0,
      notificacoesNaoLidas: 0,
    })
  }
  if (url.includes('/api/financeiro/lancamentos?')) {
    return new Response('[]', { headers: {
      'Content-Type': 'application/json',
      'X-Page-Number': '0', 'X-Page-Size': '5', 'X-Has-Next': 'false',
    } })
  }
  if (
    url.includes('/api/contas') ||
    url.includes('/api/financeiro/gastos-categoria') ||
    url.includes('/api/metas')
  ) {
    return jsonResponse([])
  }

  throw new Error(`Requisição não simulada: ${url}`)
}

function mockDashboard() {
  const fetchMock = vi.fn<typeof fetch>((input) =>
    Promise.resolve(dashboardResponse(String(input))),
  )
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

describe('fluxo público de autenticação', () => {
  it('mostra uma prévia sem valores financeiros inventados na landing', () => {
    openRoute('/')
    render(<App />)

    expect(screen.getByRole('img', {
      name: 'Prévia visual do painel sem dados financeiros ou informações de usuários',
    })).toBeInTheDocument()
    expect(screen.getByText('Nenhum dado financeiro nesta prévia')).toBeInTheDocument()
    expect(screen.queryByText('Atualizado agora')).not.toBeInTheDocument()
    expect(screen.queryByText(/R\$\s*\d/)).not.toBeInTheDocument()
  })

  it('redireciona uma rota protegida para o login', async () => {
    openRoute('/app')
    render(<App />)

    expect(
      await screen.findByRole('heading', { name: 'Entre na sua conta' }),
    ).toBeInTheDocument()
    expect(window.location.pathname).toBe('/entrar')
  })

  it('também protege a rota de relatórios', async () => {
    openRoute('/app/relatorios')
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Entre na sua conta' })).toBeInTheDocument()
    expect(window.location.pathname).toBe('/entrar')
  })

  it('restaura e encerra a sessão da aba', async () => {
    const user = userEvent.setup()
    const fetchMock = mockDashboard()
    const token = createTestToken()
    storeToken(token)
    openRoute('/app')
    render(<App />)

    expect(
      await screen.findByRole('heading', {
        name: 'Seu dinheiro em uma visão completa.',
      }),
    ).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Sair' }))

    expect(
      await screen.findByRole('heading', { name: 'Entre na sua conta' }),
    ).toBeInTheDocument()
    expect(screen.getByText('Sessão encerrada no servidor.')).toBeInTheDocument()
    expect(window.sessionStorage.length).toBe(0)
    expect(fetchMock.mock.calls.some(([input, options]) =>
      String(input).endsWith('/api/auth/logout') &&
      options?.method === 'POST' &&
      new Headers(options.headers).get('Authorization') === `Bearer ${token}`,
    )).toBe(true)
  })

  it('avisa quando não consegue confirmar o logout remoto e remove o token da aba', async () => {
    const user = userEvent.setup()
    storeToken(createTestToken())
    const fetchMock = vi.fn<typeof fetch>((input) => {
      if (String(input).endsWith('/api/auth/logout')) {
        return Promise.reject(new TypeError('sem conexão'))
      }
      return Promise.resolve(dashboardResponse(String(input)))
    })
    vi.stubGlobal('fetch', fetchMock)
    openRoute('/app')
    render(<App />)

    await screen.findByRole('heading', { name: 'Seu dinheiro em uma visão completa.' })
    await user.click(screen.getByRole('button', { name: 'Sair' }))

    expect(await screen.findByRole('heading', { name: 'Entre na sua conta' })).toBeInTheDocument()
    expect(screen.getByText(/Não foi possível confirmar a revogação no servidor/)).toBeInTheDocument()
    expect(window.sessionStorage.length).toBe(0)
  })

  it('mantém o foco no menu móvel e fecha com Escape', async () => {
    const user = userEvent.setup()
    mockDashboard()
    storeToken(createTestToken())
    openRoute('/app')
    render(<App />)

    expect(
      await screen.findByRole('heading', {
        name: 'Seu dinheiro em uma visão completa.',
      }),
    ).toBeInTheDocument()

    const menuButton = screen.getByRole('button', { name: 'Abrir menu' })
    await user.click(menuButton)

    const menu = screen.getByRole('dialog', { name: 'Menu da aplicação' })
    expect(menu).toBeInTheDocument()
    expect(within(menu).getByRole('button', { name: 'Fechar menu' })).toHaveFocus()

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog', { name: 'Menu da aplicação' })).not.toBeInTheDocument()
    expect(menuButton).toHaveFocus()
  })

  it('conclui login e 2FA antes de liberar a área protegida', async () => {
    const user = userEvent.setup()
    const token = createTestToken()
    const fetchMock = vi.fn<typeof fetch>()
    fetchMock.mockImplementation((input) => {
      const url = String(input)
      if (url.endsWith('/api/auth/login')) {
        return Promise.resolve(jsonResponse({
          twoFactorRequired: true,
          desafioId: 'challenge-123',
          mensagem: 'Código de segurança enviado para seu e-mail',
        }))
      }
      if (url.endsWith('/api/auth/2fa/verificar')) {
        return Promise.resolve(jsonResponse({ token }))
      }
      return Promise.resolve(dashboardResponse(url))
    })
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
        name: 'Seu dinheiro em uma visão completa.',
      }),
    ).toBeInTheDocument()
    expect(window.location.pathname).toBe('/app')
    expect(screen.getAllByText('sara@example.com').length).toBeGreaterThan(0)

    const authCalls = fetchMock.mock.calls.filter(([input]) =>
      String(input).includes('/api/auth/'),
    )
    expect(authCalls).toHaveLength(2)
    expect(authCalls[0][0]).toBe(
      `${apiBaseUrl}/api/auth/login`,
    )
    expect(JSON.parse(String(authCalls[0][1]?.body))).toEqual({
      email: 'sara@example.com',
      senha: 'SenhaSegura123',
    })
    expect(JSON.parse(String(authCalls[1][1]?.body))).toEqual({
      desafioId: 'challenge-123',
      codigo: '654321',
    })
  }, 10_000)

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

  it('permite conferir e ocultar a senha antes de entrar', async () => {
    const user = userEvent.setup()
    openRoute('/entrar')
    render(<App />)

    const password = screen.getByLabelText('Senha')
    await user.type(password, 'SenhaFicticia123')
    expect(password).toHaveAttribute('type', 'password')

    await user.click(screen.getByRole('button', { name: 'Mostrar senha' }))
    expect(password).toHaveAttribute('type', 'text')
    expect(screen.getByRole('button', { name: 'Ocultar senha' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )

    await user.click(screen.getByRole('button', { name: 'Ocultar senha' }))
    expect(password).toHaveAttribute('type', 'password')
  })
})
