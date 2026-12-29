import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import App from '../App'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'
import { DashboardPage } from './DashboardPage'

// Dados sintéticos usados somente nos testes, nunca como fallback da interface.
const dashboard = {
  perfil: null, patrimonioTotal: 2300, valorInvestido: 250,
  lucroTotal: 10, lucroRealizado: 0, lucroNaoRealizado: 10,
  rentabilidadePercentual: 4, rentabilidadeCalculavel: true, quantidadeAtivos: 1,
  receitasMes: 500, despesasMes: 45, aportesMes: 0,
  resgatesMes: 0, saldoLivreMes: 455, metasAtivas: 1,
  metasConcluidas: 0, notificacoesNaoLidas: 1,
}
const accounts = [{ id: 1, nome: 'Conta sintética', tipo: 'CORRENTE',
  instituicao: null, saldoAtual: 2050 }]
const transactions = [{ id: 1, contaNome: 'Conta sintética', tipo: 'DESPESA',
  categoria: 'ALIMENTACAO', descricao: 'Despesa de teste', valor: 45,
  dataLancamento: '2026-12-08' }]
const categories = [{ categoria: 'ALIMENTACAO', valor: 45 }]
const goals = [{ id: 1, nome: 'Meta de teste', concluida: false,
  percentualConcluido: 50, valorAtual: 50, valorAlvo: 100 }]

function recentPage(items: typeof transactions, hasNext = false, headers: Record<string, string> = {}) {
  return new Response(JSON.stringify(items), { headers: {
    'Content-Type': 'application/json',
    'X-Page-Number': '0', 'X-Page-Size': '5', 'X-Has-Next': String(hasNext),
    ...headers,
  } })
}

function renderDashboard(token = createTestToken()) {
  storeToken(token)
  render(<MemoryRouter><AuthProvider><DashboardPage /></AuthProvider></MemoryRouter>)
}

function responseFor(input: RequestInfo | URL) {
  const url = String(input)
  if (url.endsWith('/api/dashboard')) return jsonResponse(dashboard)
  if (url.endsWith('/api/contas')) return jsonResponse(accounts)
  if (url.includes('/api/financeiro/lancamentos?')) return recentPage(transactions)
  if (url.includes('/api/financeiro/gastos-categoria?')) return jsonResponse(categories)
  if (url.endsWith('/api/metas')) return jsonResponse(goals)
  throw new Error(`Rota inesperada no teste: ${url}`)
}

function failedResponse(message: string) {
  return jsonResponse({ erro: 'Serviço indisponível', mensagem: message, status: 503 }, 503)
}

function recentCalls(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return fetchMock.mock.calls.filter(([input]) =>
    new URL(String(input), 'http://localhost').pathname === '/api/financeiro/lancamentos')
}

it('busca somente cinco lançamentos com Bearer; totais vêm de fontes independentes', async () => {
  const token = createTestToken()
  const now = new Date()
  const recent = Array.from({ length: 5 }, (_, index) => ({
    ...transactions[0], id: 6 - index, descricao: `Lançamento ${6 - index}`, valor: 1,
  }))
  const fetchMock = vi.fn<typeof fetch>((input) => Promise.resolve(
    String(input).includes('/api/financeiro/lancamentos?')
      ? recentPage(recent, true) : responseFor(input),
  ))
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard(token)

  const panel = screen.getByRole('heading', { name: 'Atividade recente' }).closest('article')!
  expect(await within(panel).findByText('Lançamento 6')).toBeInTheDocument()
  expect(panel.querySelectorAll('.transaction-item')).toHaveLength(5)
  expect(within(panel).getByText('Lançamento 2')).toBeInTheDocument()
  expect(within(panel).queryByText('Lançamento 1')).not.toBeInTheDocument()
  expect(within(panel).getByRole('link', { name: 'Ver todas' })).toHaveAttribute('href', '/app/transacoes')

  const calls = recentCalls(fetchMock)
  expect(calls).toHaveLength(1)
  const url = new URL(String(calls[0][0]), 'http://localhost')
  expect(url.searchParams.get('ano')).toBe(String(now.getFullYear()))
  expect(url.searchParams.get('mes')).toBe(String(now.getMonth() + 1))
  expect(url.searchParams.get('pagina')).toBe('0')
  expect(url.searchParams.get('tamanho')).toBe('5')
  expect(new Headers(calls[0][1]?.headers).get('Authorization')).toBe(`Bearer ${token}`)
  expect(await screen.findByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
  const hero = screen.getByRole('region', { name: 'Resumo de patrimônio e fluxo' })
  expect(within(hero).getByText(/^R\$\s*500,00$/)).toBeInTheDocument()
  expect(within(hero).getByText(/^R\$\s*45,00$/)).toBeInTheDocument()
  expect(within(hero).getByText('4,0%')).toBeInTheDocument()
  expect(within(hero).getByText('Custo das posições abertas')).toBeInTheDocument()
  expect(within(screen.getByText('Saldo em contas').closest('article')!)
    .getByText(/^R\$\s*2\.050,00$/)).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(5)
})

it('retém lucro realizado mas não mostra percentual sem custo aberto no dashboard', async () => {
  vi.stubGlobal('fetch', vi.fn<typeof fetch>((input) => Promise.resolve(
    String(input).endsWith('/api/dashboard') ? jsonResponse({
      ...dashboard, valorInvestido: 0, lucroTotal: 2,
      lucroRealizado: 2, lucroNaoRealizado: 0,
      rentabilidadePercentual: 0, rentabilidadeCalculavel: false,
      quantidadeAtivos: 0,
    }) : responseFor(input),
  )))
  renderDashboard()

  const hero = screen.getByRole('region', { name: 'Resumo de patrimônio e fluxo' })
  expect(await within(hero).findByText('Rentabilidade indisponível')).toBeInTheDocument()
  expect(within(hero).getByText(/R\$\s*2,00 em resultado/)).toBeInTheDocument()
  expect(within(hero).queryByText('0,0%')).not.toBeInTheDocument()
  const metric = screen.getByText('Resultado não realizado').closest('article')!
  expect(metric).toHaveTextContent('Rentabilidade indisponível')
  expect(metric).not.toHaveTextContent('0,0% de rentabilidade')
})

it.each([
  ['headers ausentes', () => jsonResponse(transactions), 'A API não confirmou a paginação da lista. Tente novamente.'],
  ['tamanho incompatível', () => recentPage(transactions, false, { 'X-Page-Size': '25' }), 'A API não confirmou a paginação da lista. Tente novamente.'],
  ['objeto em vez de array', () => new Response('{"items":[]}', { headers: {
    'Content-Type': 'application/json', 'X-Page-Number': '0', 'X-Page-Size': '5', 'X-Has-Next': 'false',
  } }), 'A API não confirmou a paginação da lista. Tente novamente.'],
  ['JSON truncado', () => new Response('[{"id":', { headers: {
    'Content-Type': 'application/json', 'X-Page-Number': '0', 'X-Page-Size': '5', 'X-Has-Next': 'false',
  } }), 'O servidor não confirmou o resultado da operação.'],
  ['mais de cinco itens', () => recentPage(Array.from({ length: 6 }, (_, id) => ({
    ...transactions[0], id,
  }))), 'A API não confirmou a paginação da lista. Tente novamente.'],
  ['próxima página sem cinco itens', () => recentPage(transactions, true), 'A API não confirmou a paginação da lista. Tente novamente.'],
])('rejeita %s na prévia sem zerar indicadores e recupera só essa seção', async (_case, invalid, expectedMessage) => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = vi.fn<typeof fetch>((input) => Promise.resolve(
    String(input).includes('/api/financeiro/lancamentos?') && attempts++ === 0
      ? invalid() : responseFor(input),
  ))
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  const panel = screen.getByRole('heading', { name: 'Atividade recente' }).closest('article')!
  expect(await within(panel).findByText(expectedMessage))
    .toBeInTheDocument()
  expect(within(panel).queryByText('Seu mês começa aqui')).not.toBeInTheDocument()
  expect(await screen.findByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
  expect(within(screen.getByText('Saldo em contas').closest('article')!)
    .getByText(/^R\$\s*2\.050,00$/)).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(5)

  await user.click(within(panel).getByRole('button', { name: 'Tentar novamente' }))
  expect(await within(panel).findByText('Despesa de teste')).toBeInTheDocument()
  expect(recentCalls(fetchMock)).toHaveLength(2)
  expect(fetchMock).toHaveBeenCalledTimes(6)
})

it('erro HTTP na prévia mantém o fluxo mensal e permite retry sem refazer as demais consultas', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = vi.fn<typeof fetch>((input) => Promise.resolve(
    String(input).includes('/api/financeiro/lancamentos?') && attempts++ === 0
      ? failedResponse('Atividade indisponível') : responseFor(input),
  ))
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  const panel = screen.getByRole('heading', { name: 'Atividade recente' }).closest('article')!
  expect(await within(panel).findByText('Atividade indisponível')).toBeInTheDocument()
  expect(within(panel).queryByText('Seu mês começa aqui')).not.toBeInTheDocument()
  expect(await screen.findByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
  await user.click(within(panel).getByRole('button', { name: 'Tentar novamente' }))
  expect(await within(panel).findByText('Despesa de teste')).toBeInTheDocument()
  expect(recentCalls(fetchMock)).toHaveLength(2)
  expect(fetchMock).toHaveBeenCalledTimes(6)
})

it('somente uma página vazia validada mostra estado vazio, sem converter falhas em zero', async () => {
  const fetchMock = vi.fn<typeof fetch>((input) => Promise.resolve(
    String(input).includes('/api/financeiro/lancamentos?')
      ? recentPage([]) : responseFor(input),
  ))
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  const panel = screen.getByRole('heading', { name: 'Atividade recente' }).closest('article')!
  expect(await within(panel).findByText('Seu mês começa aqui')).toBeInTheDocument()
  expect(within(panel).getByRole('link', { name: 'Fazer primeiro lançamento' }))
    .toHaveAttribute('href', '/app/transacoes')
  expect(within(panel).queryByRole('alert')).not.toBeInTheDocument()
  expect(recentCalls(fetchMock)).toHaveLength(1)
  expect(await screen.findByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
})

it('mostra seções reais enquanto o resumo ainda carrega', async () => {
  let releaseOverview!: (response: Response) => void
  const pendingOverview = new Promise<Response>((resolve) => { releaseOverview = resolve })
  const fetchMock = vi.fn<typeof fetch>((input) => String(input).endsWith('/api/dashboard')
    ? pendingOverview : Promise.resolve(responseFor(input)))
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  expect(await screen.findByText('Despesa de teste')).toBeInTheDocument()
  expect(screen.getByText('Meta de teste')).toBeInTheDocument()
  expect(screen.getByText('Carregando patrimônio e fluxo mensal…')).toBeInTheDocument()
  expect(within(screen.getByText('Saldo em contas').closest('article')!).getByText(/^R\$\s*2\.050,00$/)).toBeInTheDocument()
  expect(screen.queryByText('Seu mês começa aqui')).not.toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(5)

  releaseOverview(jsonResponse(dashboard))
  expect(await screen.findByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
  expect(screen.getByRole('heading', { name: 'Entradas e saídas' })).toBeInTheDocument()
})

it('mantém resumo e demais seções quando categorias falham e tenta apenas essa seção', async () => {
  const user = userEvent.setup()
  let categoryAttempts = 0
  const fetchMock = vi.fn<typeof fetch>((input) => {
    if (String(input).includes('/api/financeiro/gastos-categoria?') && categoryAttempts++ === 0) {
      return Promise.resolve(failedResponse('Categorias indisponíveis'))
    }
    return Promise.resolve(responseFor(input))
  })
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  expect(await screen.findByText('Categorias indisponíveis')).toBeInTheDocument()
  const categoryPanel = screen.getByRole('heading', { name: 'Por categoria' }).closest('article')!
  expect(within(categoryPanel).queryByText('Sem despesas no período')).not.toBeInTheDocument()
  expect(within(categoryPanel).queryByText(/^R\$\s*0,00$/)).not.toBeInTheDocument()
  expect(screen.getByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
  expect(screen.getByText('Despesa de teste')).toBeInTheDocument()
  expect(screen.getByText('Meta de teste')).toBeInTheDocument()

  await user.click(within(categoryPanel).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(categoryAttempts).toBe(2))
  expect(await within(categoryPanel).findAllByText(/^R\$\s*45,00$/)).toHaveLength(2)
  expect(fetchMock).toHaveBeenCalledTimes(6)
})

it('não inventa patrimônio nem zera métricas se o resumo falhar; recupera sem recarregar contas', async () => {
  const user = userEvent.setup()
  let overviewAttempts = 0
  const fetchMock = vi.fn<typeof fetch>((input) => {
    if (String(input).endsWith('/api/dashboard') && overviewAttempts++ === 0) {
      return Promise.resolve(failedResponse('Resumo indisponível'))
    }
    return Promise.resolve(responseFor(input))
  })
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  const hero = screen.getByRole('region', { name: 'Resumo de patrimônio e fluxo' })
  expect(await within(hero).findByText('Resumo indisponível')).toBeInTheDocument()
  expect(screen.queryByText('Patrimônio total')).not.toBeInTheDocument()
  expect(within(screen.getByText('Resultado não realizado').closest('article')!).getByText('Indisponível')).toBeInTheDocument()
  expect(within(screen.getByText('Saldo em contas').closest('article')!).getByText(/^R\$\s*2\.050,00$/)).toBeInTheDocument()
  expect(screen.getByText('Despesa de teste')).toBeInTheDocument()
  expect(screen.getByText('Meta de teste')).toBeInTheDocument()

  await user.click(within(hero).getByRole('button', { name: 'Tentar novamente' }))
  expect(await screen.findByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()
  expect(overviewAttempts).toBe(2)
  expect(fetchMock).toHaveBeenCalledTimes(6)
})

it('recupera contas sem zerar saldo nem repetir consultas das outras seções', async () => {
  const user = userEvent.setup()
  let accountAttempts = 0
  const fetchMock = vi.fn<typeof fetch>((input) => {
    if (String(input).endsWith('/api/contas') && accountAttempts++ === 0) {
      return Promise.resolve(failedResponse('Contas indisponíveis'))
    }
    return Promise.resolve(responseFor(input))
  })
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  const accountPanel = screen.getByRole('heading', { name: 'Minhas contas' }).closest('article')!
  expect(await within(accountPanel).findByText('Contas indisponíveis')).toBeInTheDocument()
  const metric = screen.getByText('Saldo em contas').closest('article')!
  expect(within(metric).getByText('Indisponível')).toBeInTheDocument()
  expect(within(metric).queryByText(/^R\$\s*0,00$/)).not.toBeInTheDocument()
  expect(within(accountPanel).queryByText('Nenhuma conta cadastrada')).not.toBeInTheDocument()
  expect(screen.getByText(/^R\$\s*2\.300,00$/)).toBeInTheDocument()

  await user.click(within(accountPanel).getByRole('button', { name: 'Tentar novamente' }))
  expect(await within(accountPanel).findByText('Conta sintética')).toBeInTheDocument()
  expect(within(metric).getByText(/^R\$\s*2\.050,00$/)).toBeInTheDocument()
  expect(accountAttempts).toBe(2)
  expect(fetchMock).toHaveBeenCalledTimes(6)
})

it('mostra falha, não estado vazio, quando todas as fontes estão indisponíveis', async () => {
  const fetchMock = vi.fn<typeof fetch>().mockImplementation(() => Promise.resolve(failedResponse('Falha de teste')))
  vi.stubGlobal('fetch', fetchMock)
  renderDashboard()

  await waitFor(() => expect(screen.getAllByText('Falha de teste')).toHaveLength(5))
  expect(screen.queryByText('Nenhuma conta cadastrada')).not.toBeInTheDocument()
  expect(screen.queryByText('Crie um objetivo')).not.toBeInTheDocument()
  expect(screen.queryByText('Sem despesas no período')).not.toBeInTheDocument()
  expect(screen.queryByText(/^R\$\s*0,00$/)).not.toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(5)
})

it('encerra a sessão quando qualquer fonte do dashboard retorna 401', async () => {
  vi.stubGlobal('fetch', vi.fn<typeof fetch>((input) => {
    const url = String(input)
    if (url.endsWith('/api/dashboard')) return Promise.resolve(jsonResponse({
      status: 401, erro: 'Sessão expirada', mensagem: 'Entre novamente',
    }, 401))
    if (url.endsWith('/api/notificacoes/nao-lidas/count')) return Promise.resolve(jsonResponse(0))
    return Promise.resolve(responseFor(input))
  }))
  storeToken(createTestToken())
  window.history.replaceState(null, '', '/app')
  render(<App />)

  expect(await screen.findByRole('heading', { name: 'Entre na sua conta' })).toBeInTheDocument()
  expect(window.sessionStorage.length).toBe(0)
})

it('encerra a sessão se a prévia paginada retornar 401', async () => {
  const token = createTestToken()
  const fetchMock = vi.fn<typeof fetch>((input) => Promise.resolve(
    String(input).includes('/api/financeiro/lancamentos?')
      ? jsonResponse({ status: 401, erro: 'Sessão expirada', mensagem: 'Entre novamente' }, 401)
      : String(input).endsWith('/api/notificacoes/nao-lidas/count')
        ? jsonResponse(0) : responseFor(input),
  ))
  vi.stubGlobal('fetch', fetchMock)
  storeToken(token)
  window.history.replaceState(null, '', '/app')
  render(<App />)

  expect(await screen.findByRole('heading', { name: 'Entre na sua conta' })).toBeInTheDocument()
  expect(window.sessionStorage.length).toBe(0)
  expect(new Headers(recentCalls(fetchMock)[0][1]?.headers).get('Authorization'))
    .toBe(`Bearer ${token}`)
})
