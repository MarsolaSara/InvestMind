import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import App from '../App'
import type { GastoCategoria, ResumoMensal } from '../api/finance'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'
import { monthName } from '../utils/format'
import { ReportsPage } from './ReportsPage'

// Valores exclusivamente sintéticos nos mocks; não são dados de exemplo do produto.
const categories: GastoCategoria[] = [
  { categoria: 'TRANSPORTE', valor: 20 }, { categoria: 'ALIMENTACAO', valor: 40 },
  { categoria: 'MORADIA', valor: 100 }, { categoria: 'CARTAO', valor: 80 },
  { categoria: 'LAZER', valor: 5 }, { categoria: 'EDUCACAO', valor: 5 },
]

function summary(year: number, month: number): ResumoMensal {
  const receitas = month * 100
  const despesas = 250
  const aportes = 20
  const resgates = 5
  return { ano: year, mes: month, receitas, despesas, aportes, resgates,
    investimentoLiquido: aportes - resgates, saldoLivre: receitas - despesas - aportes + resgates }
}

function period(input: RequestInfo | URL) {
  const url = new URL(String(input), 'http://localhost')
  return { url, year: Number(url.searchParams.get('ano')), month: Number(url.searchParams.get('mes')) }
}

type Respond = (url: URL, year: number, month: number) => Response | Promise<Response>

function mockApi(responses: { summary?: Respond; categories?: Respond } = {}) {
  const fetchMock = vi.fn<typeof fetch>((input) => {
    const { url, year, month } = period(input)
    if (url.pathname === '/api/financeiro/resumo') {
      return Promise.resolve(responses.summary?.(url, year, month) ?? jsonResponse(summary(year, month)))
    }
    if (url.pathname === '/api/financeiro/gastos-categoria') {
      return Promise.resolve(responses.categories?.(url, year, month) ?? jsonResponse(categories))
    }
    if (url.pathname === '/api/notificacoes/nao-lidas/count') return Promise.resolve(jsonResponse(0))
    throw new Error(`Rota inesperada: ${url.pathname}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage(token = createTestToken()) {
  storeToken(token)
  render(<MemoryRouter><AuthProvider><ReportsPage /></AuthProvider></MemoryRouter>)
  return token
}

function requests(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>, path: string) {
  return fetchMock.mock.calls.filter(([input]) => period(input).url.pathname === path)
}

function reportPanels() {
  const section = screen.getByRole('region', { name: 'Comparação entre competências' })
  return within(section).getAllByRole('article')
}

function differencePanel() {
  return screen.getByRole('heading', { name: 'Diferença absoluta' }).closest('article')!
}

function differenceRow(label: string) {
  return within(differencePanel()).getByText(label).closest('div')!
}

function mockDownload() {
  const createUrl = vi.fn((file: Blob) => { void file; return 'blob:relatorio-teste' })
  const revokeUrl = vi.fn()
  vi.stubGlobal('URL', class extends URL {
    static createObjectURL = createUrl
    static revokeObjectURL = revokeUrl
  })
  const links: HTMLAnchorElement[] = []
  const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    links.push(this)
  })
  return { createUrl, revokeUrl, click, links }
}

it('compara mês atual e anterior sem buscar páginas de lançamentos nem truncar categorias', async () => {
  const now = new Date()
  const previous = new Date(now.getFullYear(), now.getMonth() - 1, 1)
  const fetchMock = mockApi()
  const token = renderPage()
  const [selected, earlier] = reportPanels()

  expect(await within(selected).findByText('Receitas')).toBeInTheDocument()
  expect(within(selected).getByRole('heading', { name: monthName(now.getFullYear(), now.getMonth() + 1) })).toBeInTheDocument()
  expect(within(earlier).getByRole('heading', { name: monthName(previous.getFullYear(), previous.getMonth() + 1) })).toBeInTheDocument()
  expect(within(selected).getByText(/^R\$\s*15,00$/)).toBeInTheDocument()
  expect(within(selected).getByText(/^R\$\s*250,00$/)).toBeInTheDocument()
  expect(within(differenceRow('Receitas')).getByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(within(differenceRow('Despesas')).getByText(/^R\$\s*0,00$/)).toBeInTheDocument()
  expect(within(differenceRow('Investimento líquido')).getByText(/^R\$\s*0,00$/)).toBeInTheDocument()
  expect(within(differenceRow('Saldo livre')).getByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(differencePanel()).not.toHaveTextContent('%')
  expect(await screen.findByRole('heading', { name: 'Despesas por categoria' })).toBeInTheDocument()
  const categoryPanel = screen.getByRole('heading', { name: 'Despesas por categoria' }).closest('article')!
  await waitFor(() => expect(within(categoryPanel).getAllByRole('listitem')).toHaveLength(categories.length))
  expect(within(categoryPanel).getAllByRole('listitem').map((item) => item.textContent?.split('R$')[0]))
    .toEqual(['Moradia', 'Cartao', 'Alimentacao', 'Transporte', 'Educacao', 'Lazer'])

  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(1)
  expect(requests(fetchMock, '/api/financeiro/lancamentos')).toHaveLength(0)
  for (const [input, options] of fetchMock.mock.calls) {
    expect(period(input).url.searchParams.has('pagina')).toBe(false)
    expect(options?.method).toBe('GET')
    expect(new Headers(options?.headers).get('Authorization')).toBe(`Bearer ${token}`)
  }
  const summaryPeriods = requests(fetchMock, '/api/financeiro/resumo').map(([input]) => period(input))
  expect(summaryPeriods.map(({ year, month }) => [year, month])).toEqual([
    [now.getFullYear(), now.getMonth() + 1],
    [previous.getFullYear(), previous.getMonth() + 1],
  ])
})

it('navega pela competência e recalcula o mês anterior sem mostrar o período antigo', async () => {
  const user = userEvent.setup()
  const now = new Date()
  const selected = new Date(now.getFullYear(), now.getMonth() - 1, 1)
  const previous = new Date(selected.getFullYear(), selected.getMonth() - 1, 1)
  const fetchMock = mockApi()
  renderPage()
  await screen.findByRole('heading', { name: 'Despesas por categoria' })
  await user.tab()
  expect(screen.getByRole('button', { name: 'Mês anterior' })).toHaveFocus()
  await user.keyboard('{Enter}')

  const [currentPanel, earlierPanel] = reportPanels()
  expect(await within(currentPanel).findByRole('heading', { name: monthName(selected.getFullYear(), selected.getMonth() + 1) })).toBeInTheDocument()
  expect(within(earlierPanel).getByRole('heading', { name: monthName(previous.getFullYear(), previous.getMonth() + 1) })).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(4)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(2)
  expect(requests(fetchMock, '/api/financeiro/resumo').slice(-2).map(([input]) => {
    const { year, month } = period(input)
    return [year, month]
  })).toEqual([[selected.getFullYear(), selected.getMonth() + 1], [previous.getFullYear(), previous.getMonth() + 1]])
})

it('em janeiro, compara corretamente com dezembro do ano anterior', async () => {
  vi.setSystemTime(new Date(2026, 0, 15, 12))
  try {
    const fetchMock = mockApi()
    renderPage()
    const [selected, earlier] = reportPanels()
    expect(await within(selected).findByRole('heading', { name: 'janeiro de 2026' })).toBeInTheDocument()
    expect(within(earlier).getByRole('heading', { name: 'dezembro de 2025' })).toBeInTheDocument()
    expect(requests(fetchMock, '/api/financeiro/resumo').map(([input]) => {
      const { year, month } = period(input)
      return [year, month]
    })).toEqual([[2026, 1], [2025, 12]])
    expect(within(differenceRow('Receitas')).getByText(/^−\s*R\$\s*1\.100,00$/)).toBeInTheDocument()
    expect(within(differenceRow('Saldo livre')).getByText(/^−\s*R\$\s*1\.100,00$/)).toBeInTheDocument()
  } finally {
    vi.useRealTimers()
  }
})

it('falha do resumo atual não cria valores e permite tentar só esse período', async () => {
  const user = userEvent.setup()
  const now = new Date()
  let attempts = 0
  const fetchMock = mockApi({ summary: (_url, year, month) => year === now.getFullYear()
    && month === now.getMonth() + 1 && attempts++ === 0
    ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Resumo indisponível' }, 503)
    : jsonResponse(summary(year, month)) })
  renderPage()
  const [selected, earlier] = reportPanels()

  expect(await within(selected).findByText('Resumo indisponível')).toBeInTheDocument()
  expect(within(differencePanel()).getByText('Diferença indisponível. Confirme os dois resumos acima.'))
    .toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Baixar CSV' })).toBeDisabled()
  expect(within(selected).queryByText('R$\u00a00,00')).not.toBeInTheDocument()
  expect(await within(earlier).findByText('Receitas')).toBeInTheDocument()
  const categoryPanel = screen.getByRole('heading', { name: 'Despesas por categoria' }).closest('article')!
  await waitFor(() => expect(within(categoryPanel).getAllByRole('listitem')).toHaveLength(6))
  await user.click(within(selected).getByRole('button', { name: 'Tentar novamente' }))

  expect(await within(selected).findByText('Saldo livre')).toBeInTheDocument()
  expect(await within(differenceRow('Receitas')).findByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(3)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(1)
})

it('falha do mês anterior não apaga o resumo selecionado nem as categorias', async () => {
  const user = userEvent.setup()
  const now = new Date()
  const previous = new Date(now.getFullYear(), now.getMonth() - 1, 1)
  let attempts = 0
  const fetchMock = mockApi({ summary: (_url, year, month) => year === previous.getFullYear()
    && month === previous.getMonth() + 1 && attempts++ === 0
    ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Comparação indisponível' }, 503)
    : jsonResponse(summary(year, month)) })
  renderPage()
  const [selected, earlier] = reportPanels()

  expect(await within(earlier).findByText('Comparação indisponível')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Baixar CSV' })).toBeDisabled()
  expect(within(differencePanel()).getByText('Diferença indisponível. Confirme os dois resumos acima.'))
    .toBeInTheDocument()
  expect(await within(selected).findByText('Receitas')).toBeInTheDocument()
  expect(within(earlier).queryByText('R$\u00a00,00')).not.toBeInTheDocument()
  await user.click(within(earlier).getByRole('button', { name: 'Tentar novamente' }))
  expect(await within(earlier).findByText('Receitas')).toBeInTheDocument()
  expect(await within(differenceRow('Receitas')).findByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(3)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(1)
})

it.each([
  ['corpo incompleto', { ano: 2026, mes: 12, receitas: 100 }],
  ['valor não numérico', { receitas: '100' }],
  ['período incorreto', { mes: 13 }],
])('rejeita %s do resumo em vez de apresentar um valor fictício', async (_case, invalid) => {
  const now = new Date()
  const fetchMock = mockApi({ summary: (_url, year, month) =>
    year === now.getFullYear() && month === now.getMonth() + 1
      ? jsonResponse(_case === 'corpo incompleto' ? invalid : { ...summary(year, month), ...invalid })
      : jsonResponse(summary(year, month)) })
  renderPage()
  const [selected, earlier] = reportPanels()
  expect(await within(selected).findByText('A API não confirmou o resumo desta competência. Tente novamente.')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Baixar CSV' })).toBeDisabled()
  expect(within(differencePanel()).getByText('Diferença indisponível. Confirme os dois resumos acima.'))
    .toBeInTheDocument()
  expect(within(selected).queryByText('Receitas')).not.toBeInTheDocument()
  expect(await within(earlier).findByText('Receitas')).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/lancamentos')).toHaveLength(0)
})

it.each([
  ['objeto em vez de array', { categoria: 'CARTAO', valor: 10 }],
  ['categoria com valor ausente', [{ categoria: 'CARTAO' }]],
  ['categoria negativa', [{ categoria: 'CARTAO', valor: -10 }]],
  ['categoria repetida', [categories[0], categories[0]]],
])('rejeita %s e reconsulta apenas as categorias', async (_case, invalid) => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ categories: () => jsonResponse(attempts++ === 0 ? invalid : categories) })
  renderPage()
  const categoryPanel = screen.getByRole('heading', { name: 'Despesas por categoria' }).closest('article')!
  expect(await within(categoryPanel).findByText('A API não confirmou as despesas por categoria. Tente novamente.')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Baixar CSV' })).toBeDisabled()
  expect(within(categoryPanel).queryByText('Nenhuma despesa por categoria')).not.toBeInTheDocument()
  const [selected, earlier] = reportPanels()
  await within(selected).findByText('Receitas')
  await within(earlier).findByText('Receitas')
  expect(within(differenceRow('Receitas')).getByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  await user.click(within(categoryPanel).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(within(categoryPanel).getAllByRole('listitem')).toHaveLength(6))
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(2)
})

it('lista de categorias validamente vazia mostra estado vazio sem alterar os resumos', async () => {
  const fetchMock = mockApi({ categories: () => jsonResponse([]) })
  renderPage()
  const categoryPanel = screen.getByRole('heading', { name: 'Despesas por categoria' }).closest('article')!
  expect(await within(categoryPanel).findByText('Nenhuma despesa por categoria')).toBeInTheDocument()
  expect(within(categoryPanel).queryByRole('alert')).not.toBeInTheDocument()
  const [selected, earlier] = reportPanels()
  expect(await within(selected).findByText('Receitas')).toBeInTheDocument()
  expect(await within(earlier).findByText('Receitas')).toBeInTheDocument()
  expect(within(differenceRow('Receitas')).getByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2)
})

it('resposta tardia do mês antigo não substitui o relatório selecionado', async () => {
  const user = userEvent.setup()
  const now = new Date()
  let release!: (response: Response) => void
  const stale = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockApi({ categories: (_url, year, month) =>
    year === now.getFullYear() && month === now.getMonth() + 1
      ? stale : jsonResponse([{ categoria: 'MORADIA', valor: 10 }]) })
  renderPage()
  await waitFor(() => expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(1))
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))
  expect(await screen.findByText('Moradia')).toBeInTheDocument()

  await act(async () => { release(jsonResponse([{ categoria: 'LAZER', valor: 50 }])); await stale })
  expect(screen.getByText('Moradia')).toBeInTheDocument()
  expect(screen.queryByText('Lazer')).not.toBeInTheDocument()
})

it('espera ambos os resumos antes de calcular, sem usar zero enquanto um carrega', async () => {
  const now = new Date()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockApi({ summary: (_url, year, month) =>
    year === now.getFullYear() && month === now.getMonth() + 1
      ? pending : jsonResponse(summary(year, month)) })
  renderPage()

  const [selected, earlier] = reportPanels()
  expect(await within(earlier).findByText('Receitas')).toBeInTheDocument()
  expect(within(selected).getByText('Carregando resumo…')).toBeInTheDocument()
  expect(within(differencePanel()).getByText('Aguardando os dois resumos…')).toBeInTheDocument()
  expect(within(differencePanel()).queryByText(/^R\$\s*0,00$/)).not.toBeInTheDocument()
  await act(async () => { release(jsonResponse(summary(now.getFullYear(), now.getMonth() + 1))); await pending })

  expect(await within(differenceRow('Receitas')).findByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2)
})

it.each([
  ['fração de centavo', 100.001],
  ['valor fora da precisão segura', Number.MAX_SAFE_INTEGER],
])('não calcula diferença com %s, mantendo os resumos disponíveis', async (_case, invalidAmount) => {
  const now = new Date()
  const fetchMock = mockApi({ summary: (_url, year, month) =>
    year === now.getFullYear() && month === now.getMonth() + 1
      ? jsonResponse({ ...summary(year, month), receitas: invalidAmount })
      : jsonResponse(summary(year, month)) })
  renderPage()

  const [selected, earlier] = reportPanels()
  expect(await within(selected).findByText('Receitas')).toBeInTheDocument()
  expect(await within(earlier).findByText('Receitas')).toBeInTheDocument()
  expect(await within(differencePanel()).findByText('Diferença indisponível: valores fora da precisão de centavos suportada.'))
    .toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Baixar CSV' })).toBeDisabled()
  expect(within(differencePanel()).queryByText(/^\+\s*R\$/)).not.toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2)
})

it('resumo atrasado do mês antigo não altera a diferença após trocar a competência', async () => {
  const user = userEvent.setup()
  const now = new Date()
  let release!: (response: Response) => void
  const stale = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockApi({ summary: (_url, year, month) =>
    year === now.getFullYear() && month === now.getMonth() + 1
      ? stale : jsonResponse(summary(year, month)) })
  renderPage()
  await waitFor(() => expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2))
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))
  expect(await within(differenceRow('Receitas')).findByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()

  await act(async () => {
    release(jsonResponse({ ...summary(now.getFullYear(), now.getMonth() + 1), receitas: 9_000 }))
    await stale
  })
  expect(within(differenceRow('Receitas')).getByText(/^\+\s*R\$\s*100,00$/)).toBeInTheDocument()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(4)
})

it('baixa CSV privado apenas por clique após três respostas completas e sem nova consulta', async () => {
  const user = userEvent.setup()
  const now = new Date()
  const fetchMock = mockApi()
  const { createUrl, click, links } = mockDownload()
  renderPage()
  const button = screen.getByRole('button', { name: 'Baixar CSV' })
  expect(button).toBeDisabled()
  expect(createUrl).not.toHaveBeenCalled()
  await waitFor(() => expect(button).toBeEnabled())
  expect(screen.getByText(/arquivo contém informações financeiras/)).toBeInTheDocument()
  const callsBefore = fetchMock.mock.calls.length

  await user.click(button)

  expect(createUrl).toHaveBeenCalledOnce()
  const file = createUrl.mock.calls[0][0] as Blob
  expect(file.type).toBe('text/csv;charset=utf-8')
  expect(file.size).toBeGreaterThan(0)
  expect(click).toHaveBeenCalledOnce()
  expect(links[0].download).toBe(`investmind-relatorio-${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}.csv`)
  expect(links[0].isConnected).toBe(false)
  expect(fetchMock).toHaveBeenCalledTimes(callsBefore)
  expect(window.localStorage.length).toBe(0)
})

it('não exporta enquanto uma fonte carrega ou falha; retry confirma os dados antes de liberar', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  let attempts = 0
  const fetchMock = mockApi({ categories: () => ++attempts === 1
    ? pending : jsonResponse(categories) })
  const { createUrl } = mockDownload()
  renderPage()
  const button = screen.getByRole('button', { name: 'Baixar CSV' })
  const panel = screen.getByRole('heading', { name: 'Despesas por categoria' }).closest('article')!
  await within(reportPanels()[0]).findByText('Receitas')
  expect(button).toBeDisabled()
  await user.click(button)
  expect(createUrl).not.toHaveBeenCalled()

  await act(async () => {
    release(jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Categorias indisponíveis' }, 503))
    await pending
  })
  expect(await within(panel).findByText('Categorias indisponíveis')).toBeInTheDocument()
  expect(button).toBeDisabled()
  await user.click(within(panel).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(button).toBeEnabled())
  expect(createUrl).not.toHaveBeenCalled()
  expect(requests(fetchMock, '/api/financeiro/resumo')).toHaveLength(2)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(2)
})

it('troca de competência desabilita CSV antigo e usa nome do novo mês só após confirmação', async () => {
  const user = userEvent.setup()
  const now = new Date()
  const previous = new Date(now.getFullYear(), now.getMonth() - 1, 1)
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  mockApi({ categories: (_url, year, month) => year === previous.getFullYear()
    && month === previous.getMonth() + 1 ? pending : jsonResponse(categories) })
  const { createUrl, links } = mockDownload()
  renderPage()
  const button = () => screen.getByRole('button', { name: 'Baixar CSV' })
  await waitFor(() => expect(button()).toBeEnabled())
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))
  expect(button()).toBeDisabled()
  await user.click(button())
  expect(createUrl).not.toHaveBeenCalled()

  await act(async () => { release(jsonResponse(categories)); await pending })
  await waitFor(() => expect(button()).toBeEnabled())
  await user.click(button())
  expect(links[0].download).toBe(`investmind-relatorio-${previous.getFullYear()}-${String(previous.getMonth() + 1).padStart(2, '0')}.csv`)
  expect(createUrl).toHaveBeenCalledOnce()
})

it('falha local ao criar o arquivo mostra erro sem baixar e permite tentar de novo', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi()
  const { createUrl, click } = mockDownload()
  createUrl.mockImplementationOnce(() => { throw new Error('Falha do navegador') })
  renderPage()
  const button = screen.getByRole('button', { name: 'Baixar CSV' })
  await waitFor(() => expect(button).toBeEnabled())
  await user.click(button)

  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível preparar o CSV')
  expect(click).not.toHaveBeenCalled()
  expect(createUrl).toHaveBeenCalledTimes(1)
  await user.click(button)
  expect(click).toHaveBeenCalledOnce()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(3)
})

it('falha ao acionar o download revoga o objeto temporário e preserva o retry', async () => {
  const user = userEvent.setup()
  mockApi()
  const { click, createUrl, revokeUrl } = mockDownload()
  click.mockImplementationOnce(() => { throw new Error('Download bloqueado') })
  renderPage()
  const button = screen.getByRole('button', { name: 'Baixar CSV' })
  await waitFor(() => expect(button).toBeEnabled())
  await user.click(button)

  expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível preparar o CSV')
  expect(createUrl).toHaveBeenCalledOnce()
  expect(revokeUrl).toHaveBeenCalledWith('blob:relatorio-teste')
  await user.click(button)
  expect(click).toHaveBeenCalledTimes(2)
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

it('401 em qualquer agregado revoga a sessão local e volta ao login', async () => {
  const fetchMock = mockApi({ categories: () =>
    jsonResponse({ status: 401, erro: 'Sessão expirada', mensagem: 'Entre novamente' }, 401) })
  storeToken(createTestToken())
  window.history.replaceState(null, '', '/app/relatorios')
  render(<App />)

  expect(await screen.findByRole('heading', { name: 'Entre na sua conta' })).toBeInTheDocument()
  expect(window.sessionStorage.length).toBe(0)
  expect(requests(fetchMock, '/api/financeiro/gastos-categoria')).toHaveLength(1)
})
