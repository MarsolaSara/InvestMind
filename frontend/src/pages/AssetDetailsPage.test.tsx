import { act, cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import type { ContaFinanceira, MercadoAtivoDetalhe, MovimentacaoInvestimento } from '../api/finance'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'
import { AssetDetailsPage } from './AssetDetailsPage'

// Somente dados sintéticos de teste; a aplicação não apresenta exemplos financeiros.
const asset: MercadoAtivoDetalhe = {
  ticker: 'TST3', nome: 'Ativo de teste', nomeLongo: null, tipoAtivo: 'ACAO',
  moeda: 'BRL', preco: 40, variacao: null, variacaoPercentual: null,
  abertura: null, fechamentoAnterior: null, maximaDia: null, minimaDia: null,
  maxima52Semanas: null, minima52Semanas: null, valorMercado: null, volume: null,
  atualizadoEm: null, cotacaoDetalhadaDisponivel: true,
  investimentoId: 91, quantidadeCarteira: 2,
}
const account: ContaFinanceira = {
  id: 5, nome: 'Conta de teste', tipo: 'CORRENTE', instituicao: null,
  saldoInicial: 5000, dataSaldoInicial: '2026-01-01', saldoAtual: 5000,
  incluirPatrimonio: true, ativa: true, dataCriacao: '2026-01-01T10:00:00',
}
const operations: MovimentacaoInvestimento[] = Array.from({ length: 12 }, (_, index) => ({
  id: 112 - index,
  tipo: index % 2 ? 'VENDA' : 'COMPRA',
  quantidade: 1, precoUnitario: 20 + index, valorTotal: 20 + index,
  lucroRealizado: 0,
  dataMovimentacao: `2026-11-${String(20 - index).padStart(2, '0')}T10:30:00`,
  contaId: 5, contaNome: 'Conta de teste',
}))

function pageResponse(items: unknown, page: number, hasNext: boolean, withHeaders = true) {
  const response = jsonResponse(items)
  if (withHeaders) {
    response.headers.set('X-Page-Number', String(page))
    response.headers.set('X-Page-Size', '8')
    response.headers.set('X-Has-Next', String(hasNext))
  }
  return response
}

function mockApi({
  detail = asset,
  marketFails = false,
  full = () => jsonResponse(operations),
  paged = (page: number) => pageResponse(operations.slice(page * 8, (page + 1) * 8), page, page === 0),
  respond,
}: {
  detail?: MercadoAtivoDetalhe
  marketFails?: boolean
  full?: () => Response | Promise<Response>
  paged?: (page: number) => Response | Promise<Response>
  respond?: (url: URL, init?: RequestInit) => Response | Promise<Response> | null
} = {}) {
  const fetchMock = vi.fn<typeof fetch>((input, init) => {
    const url = new URL(String(input), 'http://localhost')
    const custom = respond?.(url, init)
    if (custom) return Promise.resolve(custom)
    if (url.pathname === '/api/mercado/ativos/TST3/historico') return Promise.resolve(marketFails
      ? jsonResponse({ status: 502, erro: 'Falha', mensagem: 'Histórico de mercado indisponível' }, 502)
      : jsonResponse({ ticker: 'TST3', periodo: '3M', intervalo: '1d', atualizadoEm: null, pontos: [
        { data: '2026-11-01', abertura: null, maxima: null, minima: null, fechamento: 38, fechamentoAjustado: null, volume: null },
        { data: '2026-11-02', abertura: null, maxima: null, minima: null, fechamento: 39, fechamentoAjustado: null, volume: null },
      ] }))
    if (url.pathname === '/api/mercado/ativos/TST3') return Promise.resolve(jsonResponse(detail))
    if (url.pathname === '/api/contas') return Promise.resolve(jsonResponse([]))
    if (url.pathname === '/api/investimentos/91/movimentacoes') {
      return Promise.resolve(url.searchParams.has('pagina')
        ? paged(Number(url.searchParams.get('pagina')))
        : full())
    }
    throw new Error(`Rota não simulada: ${init?.method ?? 'GET'} ${url.pathname}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  storeToken(createTestToken())
  render(<MemoryRouter initialEntries={['/app/investimentos/TST3']}><AuthProvider><Routes>
    <Route path="/app/investimentos/:ticker" element={<AssetDetailsPage />} />
  </Routes></AuthProvider></MemoryRouter>)
  return fetchMock
}

function calls(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>, path: string) {
  return fetchMock.mock.calls.filter(([input]) => String(input).includes(path))
}

function operationsPanel() {
  return screen.getByRole('heading', { name: 'Histórico na sua carteira' }).closest('section')!
}

function chartPanel() {
  return screen.getByRole('heading', { name: 'Evolução do preço' }).closest('article')!
}

function posts(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return fetchMock.mock.calls.filter(([input, init]) =>
    String(input).includes('/api/investimentos') && init?.method === 'POST')
}

it('navega por operações autenticadas em blocos de oito sem carregar o histórico inteiro se mercado respondeu', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi()
  const panel = await screen.findByRole('heading', { name: 'Histórico na sua carteira' })
  expect(panel).toBeInTheDocument()
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8))
  const nav = within(operationsPanel()).getByRole('navigation', { name: 'Páginas de operações do ativo' })
  expect(nav).toHaveTextContent('Página 1')
  expect(within(nav).getByRole('button', { name: 'Anterior' })).toBeDisabled()
  expect(within(nav).getByRole('button', { name: 'Próxima' })).toBeEnabled()
  expect(within(chartPanel()).getByRole('img', { name: 'Histórico de fechamento de TST3' })).toBeInTheDocument()
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(1)
  expect(String(calls(fetchMock, '/api/investimentos/91/movimentacoes')[0][0])).toContain('pagina=0&tamanho=8')
  expect(new Headers(calls(fetchMock, '/api/investimentos/91/movimentacoes')[0][1]?.headers).get('Authorization')).toMatch(/^Bearer /)

  await user.click(within(nav).getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(within(operationsPanel()).getByText('Página 2')).toBeInTheDocument())
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(4))
  expect(within(operationsPanel()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(2)
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes').every(([input]) => String(input).includes('pagina='))).toBe(true)
})

it('não usa a primeira página como gráfico contábil; aguarda o histórico completo após falha do mercado', async () => {
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockApi({ marketFails: true, full: () => pending })
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8))
  await screen.findByText(/Confirmando o histórico contábil completo/)
  expect(within(chartPanel()).queryByRole('img')).not.toBeInTheDocument()
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(2)
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes').filter(([input]) => !String(input).includes('pagina='))).toHaveLength(1)

  await act(async () => { release(jsonResponse(operations)); await pending })
  const graph = await within(chartPanel()).findByRole('img', { name: /Preços informados nas operações de TST3; não são cotações históricas/ })
  expect(graph.querySelector('.price-chart-line')?.getAttribute('d')?.match(/ L /g)).toHaveLength(11)
  expect(chartPanel()).toHaveTextContent('Maior preço registrado')
  expect(chartPanel()).toHaveTextContent('registros contábeis completos recebidos da API')
  expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8)
})

it('histórico completo inválido não vira gráfico parcial e retry confirma todos os registros', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ marketFails: true, full: () => ++attempts === 1
    ? jsonResponse(operations.map((movement, index) => index === 11
      ? { ...movement, precoUnitario: null } : movement)) : jsonResponse(operations) })
  await screen.findByRole('heading', { name: 'Evolução do preço' })
  expect(await within(chartPanel()).findByRole('alert')).toHaveTextContent('A API não confirmou o histórico contábil completo')
  expect(within(chartPanel()).queryByRole('img')).not.toBeInTheDocument()
  expect(within(chartPanel()).getByText(/Nenhuma página parcial será usada/)).toBeInTheDocument()
  await user.click(within(chartPanel()).getByRole('button', { name: 'Tentar novamente os registros' }))
  expect(await within(chartPanel()).findByRole('img', { name: /Preços informados nas operações de TST3/ })).toBeInTheDocument()
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes').filter(([input]) => !String(input).includes('pagina='))).toHaveLength(2)
})

it('metadados paginados ausentes não viram lista vazia e retry não depende da série de mercado', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ paged: (page) => ++attempts === 1
    ? pageResponse(operations.slice(0, 8), page, true, false)
    : pageResponse(operations.slice(0, 8), page, true) })
  await screen.findByRole('heading', { name: 'Histórico na sua carteira' })
  expect(await within(operationsPanel()).findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(within(operationsPanel()).queryByText('Nenhuma operação registrada')).not.toBeInTheDocument()
  expect(within(chartPanel()).getByRole('img', { name: 'Histórico de fechamento de TST3' })).toBeInTheDocument()
  await user.click(within(operationsPanel()).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8))
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(2)
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes').every(([input]) => String(input).includes('pagina='))).toBe(true)
})

it('corpo da página com valor faltante não aparece como zero nem como histórico vazio', async () => {
  const user = userEvent.setup()
  let attempts = 0
  mockApi({ paged: (page) => ++attempts === 1
    ? pageResponse([{ ...operations[0], valorTotal: null }, ...operations.slice(1, 8)], page, true)
    : pageResponse(operations.slice(0, 8), page, true) })
  await screen.findByRole('heading', { name: 'Histórico na sua carteira' })
  expect(await within(operationsPanel()).findByText('A API não confirmou os registros desta página. Tente novamente.')).toBeInTheDocument()
  expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(0)
  expect(within(operationsPanel()).queryByText('Nenhuma operação registrada')).not.toBeInTheDocument()
  await user.click(within(operationsPanel()).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8))
})

it('falha da segunda página não conserva itens antigos nem inventa estado vazio; retry preserva a página', async () => {
  const user = userEvent.setup()
  let secondAttempts = 0
  const fetchMock = mockApi({ paged: (page) => {
    if (page === 0) return pageResponse(operations.slice(0, 8), 0, true)
    return ++secondAttempts === 1
      ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Operações temporariamente indisponíveis' }, 503)
      : pageResponse(operations.slice(8), 1, false)
  } })
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8))
  await user.click(within(operationsPanel()).getByRole('button', { name: 'Próxima' }))
  expect(await within(operationsPanel()).findByText('Operações temporariamente indisponíveis')).toBeInTheDocument()
  expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(0)
  expect(within(operationsPanel()).queryByText('Nenhuma operação registrada')).not.toBeInTheDocument()
  await user.click(within(operationsPanel()).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(4))
  expect(operationsPanel()).toHaveTextContent('Página 2')
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(3)
})

it('se página posterior ficou vazia, retorna à primeira em vez de declarar histórico vazio', async () => {
  const user = userEvent.setup()
  let firstRequests = 0
  const fetchMock = mockApi({ paged: (page) => page === 0
    ? pageResponse(operations.slice(0, 8), 0, ++firstRequests === 1)
    : pageResponse([], 1, false) })
  await waitFor(() => expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8))
  await user.click(within(operationsPanel()).getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(3))
  await waitFor(() => expect(operationsPanel()).toHaveTextContent('Página 1'))
  expect(operationsPanel().querySelectorAll('.asset-movement-list > div')).toHaveLength(8)
  expect(within(operationsPanel()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(within(operationsPanel()).queryByText('Nenhuma operação registrada')).not.toBeInTheDocument()
})

it('sem posição usa apenas uma cotação confirmada se a série falhar, sem buscar registros', async () => {
  const fetchMock = mockApi({ detail: { ...asset, investimentoId: null, quantidadeCarteira: 0 }, marketFails: true })
  expect(await screen.findByText('Nenhuma operação registrada')).toBeInTheDocument()
  expect(await within(chartPanel()).findByRole('img', { name: 'Cotação disponível de TST3; sem série histórica' })).toBeInTheDocument()
  expect(chartPanel()).toHaveTextContent('sem inventar pontos históricos')
  expect(chartPanel()).toHaveTextContent('Data da cotação não informada')
  expect(calls(fetchMock, '/api/investimentos/91/movimentacoes')).toHaveLength(0)
})

it('série HTTP 200 vazia vira indisponibilidade com retry explícito', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ respond: (url) => {
    if (url.pathname !== '/api/mercado/ativos/TST3/historico') return null
    return jsonResponse({ ticker: 'TST3', periodo: '3M', intervalo: '1d', atualizadoEm: null,
      pontos: ++attempts === 1 ? [] : [{ data: '2026-11-01', fechamento: 39, fechamentoAjustado: null }] })
  } })
  await screen.findByRole('heading', { name: 'Evolução do preço' })
  expect(await within(chartPanel()).findByText(/A série de mercado não foi entregue/)).toBeInTheDocument()
  expect(within(chartPanel()).getByRole('button', { name: 'Tentar novamente' })).toBeEnabled()
  await user.click(within(chartPanel()).getByRole('button', { name: 'Tentar novamente' }))
  expect(await within(chartPanel()).findByRole('img', { name: 'Histórico de fechamento de TST3' })).toBeInTheDocument()
  expect(calls(fetchMock, '/api/mercado/ativos/TST3/historico')).toHaveLength(2)
})

it('falha 503 das contas não oculta o histórico 200 e permite recuperar só as operações', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ respond: (url) => {
    if (url.pathname !== '/api/contas') return null
    return ++attempts === 1
      ? jsonResponse({ status: 503, erro: 'Contas indisponíveis', mensagem: 'Tente novamente' }, 503)
      : jsonResponse([account])
  } })
  await screen.findByRole('heading', { name: 'Evolução do preço' })
  expect(await within(chartPanel()).findByRole('img', { name: 'Histórico de fechamento de TST3' })).toBeInTheDocument()
  const warning = await screen.findByRole('alert')
  expect(warning).toHaveTextContent('Contas indisponíveis')
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  await user.click(within(warning).getByRole('button', { name: 'Tentar novamente as contas' }))
  await waitFor(() => expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeEnabled())
  expect(calls(fetchMock, '/api/mercado/ativos/TST3/historico')).toHaveLength(1)
})

it('troca rápida de período não exibe resposta atrasada do período anterior', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  mockApi({ respond: (url) => {
    if (url.pathname !== '/api/mercado/ativos/TST3/historico') return null
    return url.searchParams.get('periodo') === '3M' ? pending
      : jsonResponse({ ticker: 'TST3', periodo: '1M', intervalo: '1d', atualizadoEm: null,
        pontos: [{ data: '2026-11-03', fechamento: 45, fechamentoAjustado: null }] })
  } })
  await screen.findByRole('heading', { name: 'Evolução do preço' })
  await user.click(within(chartPanel()).getByRole('button', { name: '1M' }))
  expect(await within(chartPanel()).findByText('03/11/2026')).toBeInTheDocument()
  await act(async () => {
    release(jsonResponse({ ticker: 'TST3', periodo: '3M', intervalo: '1d', atualizadoEm: null,
      pontos: [{ data: '2026-10-01', fechamento: 20, fechamentoAjustado: null }] }))
    await pending
  })
  expect(within(chartPanel()).getByText('03/11/2026')).toBeInTheDocument()
  expect(within(chartPanel()).queryByText('01/10/2026')).not.toBeInTheDocument()
})

it('sem cotação nem registros não cria valor indicativo ou preço no gráfico', async () => {
  mockApi({ detail: { ...asset, preco: null, investimentoId: null, quantidadeCarteira: 0 }, marketFails: true })
  expect(await screen.findByText(/Sem cotação disponível: o valor indicativo desta posição não pode ser calculado/)).toBeInTheDocument()
  expect(screen.queryByText('Valor indicativo')).not.toBeInTheDocument()
  expect(await within(chartPanel()).findByText('Histórico indisponível para este ativo.')).toBeInTheDocument()
  expect(within(chartPanel()).queryByRole('img')).not.toBeInTheDocument()
})

it('com cotação exige preço digitado; comprovante permanece durante reconsulta lenta, falha e retry sem nova escrita', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  let detailRequests = 0
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      detailRequests += 1
      return detailRequests === 2 ? pending : jsonResponse(detailRequests === 3
        ? { ...asset, quantidadeCarteira: 3 } : asset)
    }
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return jsonResponse({ ...operations[0], id: 501, tipo: 'COMPRA', quantidade: 1,
        precoUnitario: 42, valorTotal: 42 }, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  expect(priceInput).toHaveValue(null)
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent('—')
  expect(within(dialog).queryByText(/Saldo projetado em/)).not.toBeInTheDocument()
  expect(within(dialog).getByText(/Cotação de referência:.*40,00/)).toBeInTheDocument()
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent('—')
  await user.type(priceInput, '42')
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent(/R\$\s*42,00/)
  expect(posts(fetchMock)).toHaveLength(0)
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  expect(within(dialog).getByText('Compra a registrar')).toBeInTheDocument()
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))

  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  expect(within(dialog).getByText('MOV-501')).toBeInTheDocument()
  expect(within(dialog).getByText(/Reconsultando a posição/)).toBeInTheDocument()
  expect(within(dialog).queryByText(/carteira e o histórico financeiro foram atualizados/i)).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Registrar venda' })).toBeDisabled()
  expect(posts(fetchMock)).toHaveLength(1)
  expect(JSON.parse(String(posts(fetchMock)[0][1]?.body))).toMatchObject({ precoUnitario: 42, quantidade: 1 })

  await act(async () => {
    release(jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Detalhe indisponível' }, 503))
    await pending
  })
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('O registro acima permanece confirmado')
  expect(within(dialog).getByText('MOV-501')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  await user.click(within(dialog).getByRole('button', { name: 'Tentar atualizar a posição' }))
  expect(await within(dialog).findByText(/Consulta da posição concluída/)).toBeInTheDocument()
  expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('3')
  expect(posts(fetchMock)).toHaveLength(1)
  await user.click(within(dialog).getByRole('button', { name: 'Concluir' }))
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeEnabled()
})

it('falha da reconsulta após o comprovante também avisa e pausa o detalhe depois de fechar a janela', async () => {
  const user = userEvent.setup()
  let detailRequests = 0
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      return ++detailRequests === 2
        ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Posição indisponível' }, 503)
        : jsonResponse({ ...asset, quantidadeCarteira: detailRequests === 3 ? 3 : 2 })
    }
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return jsonResponse({ ...operations[0], tipo: 'COMPRA', quantidade: 1, precoUnitario: 41, valorTotal: 41 }, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '41')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('O registro acima permanece confirmado')
  await user.click(within(dialog).getByRole('button', { name: 'Concluir' }))
  const warning = screen.getByRole('alert')
  expect(warning).toHaveTextContent('Os dados abaixo podem estar desatualizados')
  expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('2')
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  await user.click(within(warning).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeEnabled())
  expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('3')
  expect(posts(fetchMock)).toHaveLength(1)
})

it('sem cotação, apresenta POS confirmado sem esperar a listagem posterior das operações', async () => {
  const user = userEvent.setup()
  let detailRequests = 0
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  const newPosition = { ...asset, preco: null, investimentoId: null, quantidadeCarteira: 0 }
  const fetchMock = mockApi({ detail: newPosition, respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      return jsonResponse(++detailRequests === 1 ? newPosition
        : { ...newPosition, investimentoId: 99, quantidadeCarteira: 2 })
    }
    if (url.pathname === '/api/investimentos' && init?.method === 'POST') {
      return jsonResponse({ id: 99, ticker: 'TST3', tipoAtivo: 'ACAO' }, 201)
    }
    if (url.pathname === '/api/investimentos/99/movimentacoes') {
      return url.searchParams.has('pagina')
        ? pending
        : jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Leitura não disponível' }, 503)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  expect(within(dialog).getByText('Cotação de referência: indisponível')).toBeInTheDocument()
  expect(within(dialog).getByLabelText(/Preço unitário informado/)).toHaveValue(null)
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent('—')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '2')
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  await user.type(priceInput, '0.0001')
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent('—')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  expect(within(dialog).getByRole('alert')).toHaveTextContent('representável em centavos')
  expect(posts(fetchMock)).toHaveLength(0)
  await user.clear(priceInput)
  await user.type(priceInput, '45')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  expect(within(dialog).getByText('POS-99')).toBeInTheDocument()
  expect(within(dialog).getByText('Total estimado com os dados informados').parentElement).toHaveTextContent(/R\$\s*90,00/)
  expect(within(dialog).queryByText('MOV-900')).not.toBeInTheDocument()
  expect(posts(fetchMock)).toHaveLength(1)
  await waitFor(() => expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('2'))
  expect(within(dialog).getByText('POS-99')).toBeInTheDocument()
  expect(within(dialog).getByText(/A lista de operações é carregada separadamente/)).toBeInTheDocument()
  expect(within(operationsPanel()).getByRole('status', { name: 'Carregando operações do ativo…' })).toBeInTheDocument()
  expect(calls(fetchMock, '/api/investimentos/99/movimentacoes').filter(([input]) => !String(input).includes('pagina='))).toHaveLength(0)
  await user.click(within(dialog).getByRole('button', { name: 'Concluir' }))
  await act(async () => {
    release(pageResponse([{ ...operations[0], id: 900, quantidade: 2, precoUnitario: 45, valorTotal: 90 }], 0, false))
    await pending
  })
  await waitFor(() => expect(within(operationsPanel()).getByText('Página 1')).toBeInTheDocument())
})

it.each([
  { reason: 'ID ausente', corrupt: (movement: MovimentacaoInvestimento) => ({ ...movement, id: null }) },
  { reason: 'conta diferente', corrupt: (movement: MovimentacaoInvestimento) => ({ ...movement, contaId: 6 }) },
  { reason: 'total com fração de centavo', corrupt: (movement: MovimentacaoInvestimento) => ({ ...movement, valorTotal: 1.005 }) },
  { reason: 'total diferente do produto', corrupt: (movement: MovimentacaoInvestimento) => ({ ...movement, valorTotal: 45 }) },
])('resposta 2xx da movimentação com $reason não vira comprovante; retry preserva corpo e chave', async ({ corrupt }) => {
  const user = userEvent.setup()
  let writes = 0
  let reads = 0
  const confirmed = { ...operations[0], id: 701, tipo: 'COMPRA' as const,
    quantidade: 1, precoUnitario: 44, valorTotal: 44 }
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      return jsonResponse({ ...asset, quantidadeCarteira: ++reads === 1 ? 2 : 3 })
    }
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return jsonResponse(++writes === 1 ? corrupt(confirmed) : confirmed, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '44')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))

  expect(await within(dialog).findByRole('alert')).toHaveTextContent('O registro pode ter ocorrido')
  expect(within(dialog).queryByRole('heading', { name: 'Registro concluído' })).not.toBeInTheDocument()
  expect(within(dialog).queryByText(/MOV-undefined|MOV-701/)).not.toBeInTheDocument()
  expect(within(dialog).getByRole('button', { name: 'Voltar' })).toBeDisabled()
  await waitFor(() => expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('3'))
  expect(posts(fetchMock)).toHaveLength(1)

  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  expect(within(dialog).getByText('MOV-701')).toBeInTheDocument()
  expect(posts(fetchMock)).toHaveLength(2)
  const [first, second] = posts(fetchMock).map(([, init]) => ({
    body: String(init?.body), key: new Headers(init?.headers).get('Idempotency-Key'),
  }))
  expect(first.key).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(second).toEqual(first)
})

it('resposta 2xx incoerente da primeira compra não troca POST de criação por movimentação após reconsulta', async () => {
  const user = userEvent.setup()
  const initial = { ...asset, investimentoId: null, quantidadeCarteira: 0 }
  let writes = 0
  let reads = 0
  const fetchMock = mockApi({ detail: initial, respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      return jsonResponse(++reads === 1 ? initial : { ...initial, investimentoId: 99, quantidadeCarteira: 2 })
    }
    if (url.pathname === '/api/investimentos' && init?.method === 'POST') {
      return jsonResponse({ id: 99, ticker: ++writes === 1 ? 'OUT4' : 'TST3', tipoAtivo: 'ACAO' }, 201)
    }
    if (url.pathname === '/api/investimentos/99/movimentacoes') {
      return pageResponse([{ ...operations[0], id: 900, quantidade: 2, precoUnitario: 45, valorTotal: 90 }], 0, false)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '2')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '45')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('O registro pode ter ocorrido')
  expect(within(dialog).queryByText('POS-99')).not.toBeInTheDocument()
  await waitFor(() => expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('2'))

  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  expect(within(dialog).getByText('POS-99')).toBeInTheDocument()
  expect(posts(fetchMock)).toHaveLength(2)
  expect(posts(fetchMock).every(([input]) => String(input).endsWith('/api/investimentos'))).toBe(true)
  const keys = posts(fetchMock).map(([, init]) => new Headers(init?.headers).get('Idempotency-Key'))
  expect(keys[0]).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(keys[1]).toBe(keys[0])
  expect(posts(fetchMock)[0][1]?.body).toBe(posts(fetchMock)[1][1]?.body)
})

it('ao fechar uma confirmação incerta, mantém alerta e bloqueia novo registro até conferência explícita', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return jsonResponse({ ...operations[0], id: null }, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('O registro pode ter ocorrido')
  await user.click(within(dialog).getByRole('button', { name: 'Fechar' }))
  const warning = screen.getByRole('alert')
  expect(warning).toHaveTextContent('confira o histórico antes de registrar outra')
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Registrar venda' })).toBeDisabled()
  await waitFor(() => expect(within(warning).getByRole('button', { name: 'Já conferi o histórico' })).toBeEnabled())
  expect(posts(fetchMock)).toHaveLength(1)
  await user.click(within(warning).getByRole('button', { name: 'Já conferi o histórico' }))
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeEnabled()
  expect(posts(fetchMock)).toHaveLength(1)
})

it('navegação não apaga a pendência do detalhe nem refaz o POST com uma chave nova', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return jsonResponse({ ...operations[0], id: null }, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('O registro pode ter ocorrido')
  expect(posts(fetchMock)).toHaveLength(1)
  cleanup()

  const afterNavigation = mockApi({ respond: (url) =>
    url.pathname === '/api/contas' ? jsonResponse([account]) : null })
  await screen.findByRole('heading', { name: 'TST3' })
  const warning = await screen.findByText(/A resposta de um registro não confirmou os dados do comprovante/)
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  expect(posts(afterNavigation)).toHaveLength(0)
  await waitFor(() => expect(within(warning.closest('div')!).getByRole('button', { name: 'Já conferi o histórico' })).toBeEnabled())
  await user.click(within(warning.closest('div')!).getByRole('button', { name: 'Já conferi o histórico' }))
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeEnabled()
  expect(posts(afterNavigation)).toHaveLength(0)
})

it('pendência da carteira impede uma nova operação guiada até conferência neste detalhe', async () => {
  window.sessionStorage.setItem('investmind.investments.write-status.42', 'uncertain')
  const user = userEvent.setup()
  const fetchMock = mockApi({ respond: (url) =>
    url.pathname === '/api/contas' ? jsonResponse([account]) : null })
  await screen.findByRole('heading', { name: 'TST3' })
  const warning = await screen.findByText(/A resposta de um registro não confirmou os dados do comprovante/)
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeDisabled()
  expect(posts(fetchMock)).toHaveLength(0)
  await waitFor(() => expect(within(warning.closest('div')!).getByRole('button', { name: 'Já conferi o histórico' })).toBeEnabled())
  await user.click(within(warning.closest('div')!).getByRole('button', { name: 'Já conferi o histórico' }))
  expect(screen.getByRole('button', { name: 'Registrar compra' })).toBeEnabled()
})

it.each([
  { cause: 'erro 503', firstResponse: () => jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Gravação indisponível' }, 503) },
  { cause: 'falha de conexão', firstResponse: () => Promise.reject(new Error('conexão encerrada')) },
])('$cause não dispara nova escrita automática; reconsulta e retry preservam a chave', async ({ firstResponse }) => {
  const user = userEvent.setup()
  let writes = 0
  let reads = 0
  const response = { ...operations[0], id: 703, tipo: 'COMPRA', quantidade: 1, precoUnitario: 42, valorTotal: 42 }
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      return jsonResponse({ ...asset, quantidadeCarteira: ++reads === 1 ? 2 : 3 })
    }
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return ++writes === 1 ? firstResponse() : jsonResponse(response, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toBeInTheDocument()
  expect(within(dialog).getByText(/A tentativa anterior pode ter sido registrada/)).toBeInTheDocument()
  expect(within(dialog).getByRole('button', { name: 'Voltar' })).toBeDisabled()
  expect(within(dialog).queryByRole('heading', { name: 'Registro concluído' })).not.toBeInTheDocument()
  await waitFor(() => expect(screen.getByText('Quantidade registrada').parentElement).toHaveTextContent('3'))
  expect(posts(fetchMock)).toHaveLength(1)

  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  expect(within(dialog).getByText('MOV-703')).toBeInTheDocument()
  const attempts = posts(fetchMock).map(([, init]) => ({
    body: String(init?.body), key: new Headers(init?.headers).get('Idempotency-Key'),
  }))
  expect(attempts).toHaveLength(2)
  expect(attempts[1]).toEqual(attempts[0])
})

it('erro de validação explícito libera correção e usa nova chave, ao contrário de resultado incerto', async () => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return ++writes === 1
        ? jsonResponse({ status: 400, erro: 'Dados inválidos', mensagem: 'Data inválida' }, 400)
        : jsonResponse({ ...operations[0], tipo: 'COMPRA', quantidade: 1,
          precoUnitario: 45, valorTotal: 45 }, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '44')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Data inválida')
  expect(within(dialog).getByRole('button', { name: 'Voltar' })).toBeEnabled()
  await user.click(within(dialog).getByRole('button', { name: 'Voltar' }))
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  await user.clear(priceInput)
  await user.type(priceInput, '45')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  const keys = posts(fetchMock).map(([, init]) => new Headers(init?.headers).get('Idempotency-Key'))
  expect(keys).toHaveLength(2)
  expect(keys[0]).not.toBe(keys[1])
})

it('422 após retry incerto não permite outra chave guiada antes da conferência do histórico', async () => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname !== '/api/investimentos/91/movimentacoes' || init?.method !== 'POST') return null
    writes++
    if (writes === 1) return jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Sem confirmação' }, 503)
    if (writes === 2) return jsonResponse({ status: 422, erro: 'Dados inválidos', mensagem: 'Corrija o preço' }, 422)
    return jsonResponse({ ...operations[0], tipo: 'COMPRA', quantidade: 1, precoUnitario: 45, valorTotal: 45 }, 201)
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '44')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Sem confirmação')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Corrija o preço')
  expect(within(dialog).getByRole('button', { name: 'Voltar' })).toBeEnabled()
  expect(within(dialog).getByRole('button', { name: 'Confirmar registro' })).toBeDisabled()
  const acknowledgement = within(dialog).getByRole('button', { name: 'Já conferi o histórico' })
  await waitFor(() => expect(acknowledgement).toBeEnabled())
  expect(posts(fetchMock)).toHaveLength(2)
  await user.click(acknowledgement)
  await user.click(within(dialog).getByRole('button', { name: 'Voltar' }))
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  await user.clear(priceInput)
  await user.type(priceInput, '45')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
  const attempts = posts(fetchMock).map(([, init]) => ({
    body: String(init?.body), key: new Headers(init?.headers).get('Idempotency-Key'),
  }))
  expect(attempts).toHaveLength(3)
  expect(attempts[1]).toEqual(attempts[0])
  expect(attempts[2].key).not.toBe(attempts[0].key)
  expect(JSON.parse(attempts[2].body)).toMatchObject({ precoUnitario: 45 })
})

it('gravação guiada pendente mantém revisão aberta e envia somente um POST', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') return pending
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(within(dialog).getByRole('button', { name: 'Registrando…' })).toBeDisabled()
  expect(within(dialog).getByRole('button', { name: 'Voltar' })).toBeDisabled()
  await user.click(within(dialog).getByRole('button', { name: 'Fechar' }))
  expect(screen.getByRole('dialog')).toBeInTheDocument()
  expect(posts(fetchMock)).toHaveLength(1)

  await act(async () => {
    release(jsonResponse({ ...operations[0], id: 704, tipo: 'COMPRA',
      quantidade: 1, precoUnitario: 42, valorTotal: 42 }, 201))
    await pending
  })
  expect(await within(dialog).findByText('MOV-704')).toBeInTheDocument()
  expect(posts(fetchMock)).toHaveLength(1)
})

it('revisão e comprovante MOV preservam preço de quatro casas e total HALF_UP vindo da API', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/investimentos/91/movimentacoes' && init?.method === 'POST') {
      return jsonResponse({ ...operations[0], id: 705, tipo: 'COMPRA',
        quantidade: 1, precoUnitario: 1.005, valorTotal: 1.01 }, 201)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '1.005')
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent(/R\$\s*1,01/)
  expect(within(dialog).getByText(/Saldo projetado em/)).toHaveTextContent(/R\$\s*4\.998,99/)
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  expect(within(dialog).getByText('Preço unitário').parentElement).toHaveTextContent(/R\$\s*1,005/)
  expect(within(dialog).getByText('Valor total estimado').parentElement).toHaveTextContent(/R\$\s*1,01/)
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByText('MOV-705')).toBeInTheDocument()
  expect(within(dialog).getByText('Preço').parentElement).toHaveTextContent(/R\$\s*1,005/)
  expect(within(dialog).getByText('Total').parentElement).toHaveTextContent(/R\$\s*1,01/)
  expect(posts(fetchMock)).toHaveLength(1)
})

it('comprovante POS marca total HALF_UP apenas como estimativa quando a resposta não traz movimentação', async () => {
  const user = userEvent.setup()
  const initial = { ...asset, investimentoId: null, quantidadeCarteira: 0 }
  let details = 0
  const fetchMock = mockApi({ detail: initial, respond: (url, init) => {
    if (url.pathname === '/api/contas') return jsonResponse([account])
    if (url.pathname === '/api/mercado/ativos/TST3') {
      return jsonResponse(++details === 1 ? initial : { ...initial, investimentoId: 99, quantidadeCarteira: 1 })
    }
    if (url.pathname === '/api/investimentos' && init?.method === 'POST') {
      return jsonResponse({ id: 99, ticker: 'TST3', tipoAtivo: 'ACAO' }, 201)
    }
    if (url.pathname === '/api/investimentos/99/movimentacoes') {
      return pageResponse([{ ...operations[0], id: 905, quantidade: 1,
        precoUnitario: 1.005, valorTotal: 1.01 }], 0, false)
    }
    return null
  } })
  await screen.findByRole('heading', { name: 'TST3' })
  await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '1.005')
  await user.click(within(dialog).getByRole('button', { name: 'Revisar operação' }))
  await user.click(within(dialog).getByRole('checkbox'))
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar registro' }))
  expect(await within(dialog).findByText('POS-99')).toBeInTheDocument()
  expect(within(dialog).getByText('Preço informado').parentElement).toHaveTextContent(/R\$\s*1,005/)
  expect(within(dialog).getByText('Total estimado com os dados informados').parentElement).toHaveTextContent(/R\$\s*1,01/)
  expect(posts(fetchMock)).toHaveLength(1)
})
