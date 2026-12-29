import { act, cleanup, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import type { CarteiraResumo, ContaFinanceira, EvolucaoCarteira, Investimento, TipoAtivo } from '../api/finance'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'
import { currency, date, todayInput } from '../utils/format'
import { estimateInvestmentCents } from '../utils/investmentAmount'
import { InvestmentsPage } from './InvestmentsPage'

// Somente valores sintéticos em testes; nenhum dado de demonstração é entregue no produto.
const quoted: Investimento = {
  id: 1, ticker: 'TST3', nome: 'Teste B3', tipoAtivo: 'ACAO', quantidade: 2,
  precoMedio: 40, precoAtual: 45, cotacaoAtualDisponivel: true,
  valorInvestido: 80, valorAtual: 90, lucroPrejuizo: 10,
  rentabilidadePercentual: 12.5, dataCompra: null,
}
const noQuote: Investimento = {
  id: 2, ticker: 'FND1', nome: 'Teste sem cotação', tipoAtivo: 'FII', quantidade: 1,
  precoMedio: 50, precoAtual: 50, cotacaoAtualDisponivel: false,
  valorInvestido: 50, valorAtual: 50, lucroPrejuizo: 0,
  rentabilidadePercentual: 0, dataCompra: null,
}
const noProvider: Investimento = {
  id: 3, ticker: 'CRY1', nome: 'Teste sem fonte', tipoAtivo: 'CRIPTOMOEDA', quantidade: 2,
  precoMedio: 55, precoAtual: 55, cotacaoAtualDisponivel: false,
  valorInvestido: 110, valorAtual: 110, lucroPrejuizo: 0,
  rentabilidadePercentual: 0, dataCompra: null,
}
const closed: Investimento = {
  ...noQuote, id: 4, ticker: 'OUT0', tipoAtivo: 'BDR', quantidade: 0,
  valorInvestido: 0, valorAtual: 0, lucroPrejuizo: 0, rentabilidadePercentual: 0,
}
const summary: CarteiraResumo = {
  patrimonioTotal: 1230, saldoContas: 1000, valorAtualInvestimentos: 250,
  faturasEmAberto: 20, valorInvestido: 240, lucroPrejuizo: 22,
  rentabilidadePercentual: 9.17, rentabilidadeCalculavel: true, quantidadeAtivos: 3,
  lucroRealizado: 12, lucroNaoRealizado: 10,
}
const account: ContaFinanceira = {
  id: 5, nome: 'Conta de teste', tipo: 'CORRENTE', instituicao: null,
  saldoInicial: 1000, dataSaldoInicial: '2026-01-01', saldoAtual: 1000,
  incluirPatrimonio: true, ativa: true, dataCriacao: '2026-01-01T10:00:00',
}

function mockPortfolio({
  assets = [quoted, noQuote, noProvider, closed],
  current = summary,
  evolution = [],
  marketPrice = null,
  failSummary = false,
  accounts = [],
  respond,
}: {
  assets?: Investimento[]
  current?: CarteiraResumo
  evolution?: EvolucaoCarteira[]
  marketPrice?: number | null
  failSummary?: boolean
  accounts?: ContaFinanceira[]
  respond?: (url: URL, init?: RequestInit) => Response | Promise<Response> | null
} = {}) {
  const fetchMock = vi.fn<typeof fetch>((input, init) => {
    const url = new URL(String(input), 'http://localhost')
    const custom = respond?.(url, init)
    if (custom) return Promise.resolve(custom)
    if (url.pathname === '/api/carteira/resumo') return Promise.resolve(failSummary
      ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Resumo indisponível' }, 503)
      : jsonResponse(current))
    if (url.pathname === '/api/investimentos') return Promise.resolve(jsonResponse(assets))
    if (url.pathname === '/api/carteira/distribuicao') return Promise.resolve(jsonResponse([]))
    if (url.pathname === '/api/carteira/evolucao') return Promise.resolve(jsonResponse(evolution))
    if (url.pathname === '/api/contas') return Promise.resolve(jsonResponse(accounts))
    if (url.pathname === '/api/mercado/ativos') return Promise.resolve(jsonResponse({
      resultados: marketPrice === null ? [] : [{
        ticker: noQuote.ticker, nome: noQuote.nome, tipoAtivo: noQuote.tipoAtivo,
        preco: marketPrice, variacaoPercentual: null, moeda: 'BRL', setor: null, volume: null,
      }],
      atualizadoEm: null,
    }))
    throw new Error(`Rota não simulada: ${init?.method ?? 'GET'} ${url.pathname}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  storeToken(createTestToken())
  render(<MemoryRouter><AuthProvider><InvestmentsPage /></AuthProvider></MemoryRouter>)
  return fetchMock
}

function assetRow(ticker: string) {
  return screen.getByText(ticker, { selector: '.asset-cell strong' }).closest('tr')!
}

function movementPosts(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return fetchMock.mock.calls.filter(([input, init]) =>
    String(input).includes('/api/investimentos/') && String(input).includes('/movimentacoes') && init?.method === 'POST')
}

function assetPosts(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return fetchMock.mock.calls.filter(([input, init]) =>
    String(input).endsWith('/api/investimentos') && init?.method === 'POST')
}

function postRequest([input, init]: Parameters<typeof fetch>) {
  return {
    endpoint: String(input),
    body: String(init?.body),
    key: new Headers(init?.headers).get('Idempotency-Key'),
  }
}

function confirmedMovement({ id = 101, type = 'COMPRA', quantity = 1, price = 42, accountId = 5 }: {
  id?: number
  type?: 'COMPRA' | 'VENDA'
  quantity?: number
  price?: number
  accountId?: number
} = {}) {
  const cents = estimateInvestmentCents(String(quantity), String(price))
  if (cents === null) throw new Error('Valor sintético inválido no teste.')
  return {
    id, tipo: type, quantidade: quantity, precoUnitario: price, valorTotal: cents / 100,
    lucroRealizado: 0, dataMovimentacao: '2026-11-20T10:30:00',
    contaId: accountId, contaNome: 'Conta de teste',
  }
}

it('separa cotação B3, B3 sem cotação e tipo sem fonte; não conta posição zerada nem soma lista no resumo', async () => {
  const independent = { ...summary, valorAtualInvestimentos: 333, patrimonioTotal: 1313 }
  const fetchMock = mockPortfolio({ current: independent })
  const table = await screen.findByRole('table')
  expect(within(table).getAllByRole('row')).toHaveLength(5)
  expect(within(table).getByRole('columnheader', { name: 'Preço de referência' })).toBeInTheDocument()
  expect(within(table).getByRole('columnheader', { name: 'Valor da posição' })).toBeInTheDocument()
  expect(within(table).getByRole('columnheader', { name: 'Resultado da posição' })).toBeInTheDocument()
  expect(assetRow('TST3')).toHaveTextContent('Cotação B3 disponível')
  expect(assetRow('TST3')).toHaveTextContent(/R\$\s*45,00/)
  expect(assetRow('FND1')).toHaveTextContent('Preço médio · sem cotação B3')
  expect(assetRow('FND1')).toHaveTextContent(/R\$\s*50,00/)
  expect(assetRow('CRY1')).toHaveTextContent('Preço médio · sem fonte automática')
  expect(assetRow('OUT0')).toHaveTextContent('Sem posição')
  expect(assetRow('OUT0')).toHaveTextContent('Preço médio · sem cotação B3')

  const warning = screen.getByRole('status')
  expect(warning).toHaveTextContent('1 posição B3 sem cotação disponível nesta lista')
  expect(warning).toHaveTextContent('1 posição sem fonte automática de cotação')
  expect(warning).toHaveTextContent('O resumo é consultado separadamente')
  expect(warning).not.toHaveTextContent('2 posições B3')
  const card = screen.getByText('Valor de referência da carteira').closest('article')!
  expect(card).toHaveTextContent(/R\$\s*333,00/)
  expect(card).toHaveTextContent('O resultado inclui lucro realizado')
  expect(card).toHaveTextContent('consulta separada da lista e da distribuição')
  expect(card).toHaveTextContent('9,17%')
  expect(card).toHaveTextContent('Custo das posições abertas')
  expect(within(assetRow('TST3')).getByText(/R\$\s*10,00/)).toBeInTheDocument()
  expect(within(assetRow('FND1')).getByText(/R\$\s*0,00/)).toBeInTheDocument()
  expect(screen.getByText(/não incluem lucro realizado/)).toBeInTheDocument()
  expect(fetchMock.mock.calls.filter(([input]) => String(input).includes('/api/carteira/resumo'))).toHaveLength(1)
  expect(fetchMock.mock.calls.filter(([input]) => String(input).includes('/api/investimentos'))).toHaveLength(1)
})

it('não atribui à lista cotação de uma busca de mercado independente', async () => {
  const fetchMock = mockPortfolio({ marketPrice: 77 })
  await screen.findByRole('table')
  await waitFor(() => expect(fetchMock.mock.calls.some(([input]) => String(input).includes('/api/mercado/ativos?'))).toBe(true))
  await screen.findByText(/R\$\s*77,00/)
  expect(assetRow('FND1')).toHaveTextContent('Preço médio · sem cotação B3')
  expect(assetRow('FND1')).toHaveTextContent(/R\$\s*50,00/)
  expect(assetRow('FND1')).not.toHaveTextContent(/R\$\s*77,00/)
})

it('não avisa cotação faltante para posição encerrada e conserva os zeros confirmados da API', async () => {
  mockPortfolio({ assets: [closed], current: {
    ...summary, valorAtualInvestimentos: 0, valorInvestido: 0,
    lucroPrejuizo: 0, lucroNaoRealizado: 0, lucroRealizado: 0,
    rentabilidadeCalculavel: false, quantidadeAtivos: 0,
  } })
  await screen.findByRole('table')
  expect(screen.queryByRole('status')).not.toBeInTheDocument()
  expect(assetRow('OUT0')).toHaveTextContent('Sem posição')
  expect(assetRow('OUT0')).toHaveTextContent('Preço médio · sem cotação B3')
  expect(assetRow('OUT0')).toHaveTextContent(/R\$\s*0,00/)
  expect(within(assetRow('OUT0')).getByTitle('Sem custo de posição aberta para calcular percentual')).toHaveTextContent('—')
})

it('não apresenta 0% como retorno após venda total com lucro realizado', async () => {
  mockPortfolio({ assets: [closed], current: {
    ...summary, valorAtualInvestimentos: 0, valorInvestido: 0,
    lucroPrejuizo: 2, lucroNaoRealizado: 0, lucroRealizado: 2,
    rentabilidadePercentual: 0, rentabilidadeCalculavel: false,
    quantidadeAtivos: 0,
  } })
  const card = (await screen.findByText('Valor de referência da carteira')).closest('article')!
  expect(card).toHaveTextContent(/R\$\s*2,00/)
  expect(card).toHaveTextContent('Rentabilidade indisponível')
  expect(card).not.toHaveTextContent('0,0%')
  expect(card).toHaveTextContent('Custo das posições abertas')
  expect(card).not.toHaveTextContent('Total aportado')
})

it('sem confirmação do indicador pelo backend não presume percentual válido', async () => {
  mockPortfolio({ assets: [quoted], respond: (url) => url.pathname === '/api/carteira/resumo'
    ? jsonResponse({ ...summary, rentabilidadeCalculavel: undefined }) : null })
  const card = (await screen.findByText('Valor de referência da carteira')).closest('article')!
  expect(card).toHaveTextContent('Rentabilidade indisponível')
  expect(card).not.toHaveTextContent('9,17%')
})

it.each(['RENDA_FIXA', 'OUTRO'] as TipoAtivo[])('marca %s como preço médio sem fonte automática', async (type) => {
  mockPortfolio({ assets: [{ ...noProvider, tipoAtivo: type }] })
  await screen.findByRole('table')
  expect(assetRow('CRY1')).toHaveTextContent('Preço médio · sem fonte automática')
  expect(screen.getByRole('status')).toHaveTextContent('1 posição sem fonte automática de cotação')
  expect(screen.getByRole('status')).not.toHaveTextContent('posição B3 sem cotação')
})

it('identifica snapshots anteriores e substitui o snapshot de hoje pelo resumo confirmado, sem inventar preço histórico', async () => {
  const today = todayInput()
  const yesterday = new Date(Date.parse(`${today}T00:00:00Z`) - 86_400_000).toISOString().slice(0, 10)
  mockPortfolio({ evolution: [
    { data: yesterday, patrimonioTotal: 1200, valorInvestido: 240, lucroTotal: 20, rentabilidadePercentual: 8 },
    { data: today, patrimonioTotal: 999, valorInvestido: 999, lucroTotal: 999, rentabilidadePercentual: 99 },
  ] })
  const panel = (await screen.findByRole('heading', { name: 'Evolução patrimonial' })).closest('section')!
  expect(panel).toHaveTextContent('Patrimônio = contas + investimentos − faturas')
  expect(panel).toHaveTextContent('Datas anteriores são snapshots contábeis')
  expect(panel).toHaveTextContent('não são preços históricos de mercado')
  expect(within(panel).getAllByRole('img')).toHaveLength(2)
  expect(within(panel).getByRole('img', { name: `${date(yesterday)} — ${currency(1200)} · snapshot contábil` })).toBeInTheDocument()
  expect(within(panel).getByRole('img', { name: `${date(today)} — ${currency(1230)} · resumo atual da carteira` })).toBeInTheDocument()
  expect(within(panel).queryByRole('img', { name: /999/ })).not.toBeInTheDocument()
})

it('sem snapshots da API mostra apenas o resumo atual, sem alegar série de mercado', async () => {
  mockPortfolio({ assets: [quoted], evolution: [] })
  const panel = (await screen.findByRole('heading', { name: 'Evolução patrimonial' })).closest('section')!
  expect(screen.queryByRole('status')).not.toBeInTheDocument()
  expect(within(panel).getAllByRole('img')).toHaveLength(1)
  expect(within(panel).getByRole('img', { name: /resumo atual da carteira/ })).toBeInTheDocument()
  expect(panel).toHaveTextContent('não são preços históricos de mercado')
})

it('falha do resumo bloqueia a composição em vez de mostrar zero ou gráfico fabricado', async () => {
  const fetchMock = mockPortfolio({ failSummary: true })
  expect(await screen.findByText('Resumo indisponível')).toBeInTheDocument()
  expect(screen.queryByText('Valor de referência da carteira')).not.toBeInTheDocument()
  expect(screen.queryByRole('table')).not.toBeInTheDocument()
  expect(screen.queryByRole('heading', { name: 'Evolução patrimonial' })).not.toBeInTheDocument()
  expect(fetchMock.mock.calls.every(([, init]) => (init?.method ?? 'GET') === 'GET')).toBe(true)
})

it.each([
  { source: 'cotação B3', asset: quoted },
  { source: 'B3 sem cotação', asset: noQuote },
  { source: 'sem fonte automática', asset: noProvider },
])('exige preço manual com $source antes de registrar compra, sem reutilizar valor da carteira', async ({ asset }) => {
  const user = userEvent.setup()
  const fetchMock = mockPortfolio({ assets: [asset], accounts: [account], respond: (url, init) =>
    url.pathname === `/api/investimentos/${asset.id}/movimentacoes` && init?.method === 'POST'
      ? jsonResponse(confirmedMovement(), 201) : null })
  await screen.findByRole('table')
  await user.click(within(assetRow(asset.ticker)).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  expect(priceInput).toHaveValue(null)
  expect(within(dialog).getByText('Valor da operação').parentElement).toHaveTextContent('—')
  expect(within(dialog).getByText(/Cotação e preço médio são referências/)).toBeInTheDocument()
  const confirm = within(dialog).getByRole('button', { name: 'Confirmar operação' })
  expect(confirm).toBeDisabled()
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  expect(confirm).toBeDisabled()
  await user.type(priceInput, '42')
  expect(within(dialog).getByText('Valor da operação').parentElement).toHaveTextContent(/R\$\s*42,00/)
  expect(confirm).toBeEnabled()
  expect(movementPosts(fetchMock)).toHaveLength(0)
  await user.click(confirm)
  await waitFor(() => expect(movementPosts(fetchMock)).toHaveLength(1))
  const body = JSON.parse(String(movementPosts(fetchMock)[0][1]?.body)) as { precoUnitario: number; quantidade: number }
  expect(body.precoUnitario).toBe(42)
  expect(body.quantidade).toBe(1)
  expect(body.precoUnitario).not.toBe(asset.precoAtual)
})

it('posição zerada não oferece venda, inclusive após abrir um registro de compra', async () => {
  const user = userEvent.setup()
  mockPortfolio({ assets: [closed], accounts: [account] })
  await screen.findByRole('table')
  expect(within(assetRow('OUT0')).getByRole('button', { name: 'Vender' })).toBeDisabled()
  await user.click(within(assetRow('OUT0')).getByRole('button', { name: 'Comprar' }))
  expect(within(screen.getByRole('dialog')).getByRole('button', { name: 'Vender' })).toBeDisabled()
})

it('conta inativa não pode ser selecionada nem usada como origem padrão para nova operação', async () => {
  const user = userEvent.setup()
  const inactive = { ...account, id: 4, nome: 'Conta inativa', ativa: false }
  mockPortfolio({ assets: [quoted], accounts: [inactive, account] })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  const select = within(dialog).getByRole('combobox', { name: 'Conta financeira' })
  expect(select).toHaveValue(String(account.id))
  expect(within(select).queryByRole('option', { name: 'Conta inativa' })).not.toBeInTheDocument()
  expect(within(select).getByRole('option', { name: account.nome })).toBeInTheDocument()
})

it('sem conta ativa não oferece registro com uma conta que o backend recusaria', async () => {
  mockPortfolio({ assets: [quoted], accounts: [{ ...account, ativa: false }] })
  await screen.findByRole('table')
  expect(screen.getByText('Cadastre ou ative uma conta financeira para registrar compras e vendas.')).toBeInTheDocument()
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeDisabled()
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Vender' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
})

it('posição inicial não mostra valor fictício antes dos dados e usa somente o preço digitado', async () => {
  const user = userEvent.setup()
  const fetchMock = mockPortfolio({ assets: [], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos' && init?.method === 'POST'
      ? jsonResponse({ id: 13, ticker: 'TST3', tipoAtivo: 'ACAO' }, 201) : null })
  await screen.findByText('Sua carteira começa com o primeiro ativo')
  await user.click(screen.getByRole('button', { name: 'Adicionar manualmente' }))
  const dialog = screen.getByRole('dialog')
  expect(within(dialog).getByText('Valor estimado da operação').parentElement).toHaveTextContent('—')
  const submit = within(dialog).getByRole('button', { name: 'Adicionar à carteira' })
  expect(submit).toBeDisabled()
  await user.type(within(dialog).getByLabelText('Ticker ou identificador'), 'TST3')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '2')
  expect(submit).toBeDisabled()
  const priceInput = within(dialog).getByLabelText(/Preço de compra/)
  await user.type(priceInput, '0.0001')
  expect(within(dialog).getByText('Valor estimado da operação').parentElement).toHaveTextContent('—')
  expect(submit).toBeDisabled()
  await user.clear(priceInput)
  await user.type(priceInput, '50')
  expect(within(dialog).getByText('Valor estimado da operação').parentElement).toHaveTextContent(/R\$\s*100,00/)
  await user.click(submit)
  await waitFor(() => expect(fetchMock.mock.calls.filter(([input, init]) => String(input).endsWith('/api/investimentos') && init?.method === 'POST')).toHaveLength(1))
})

it('posição inicial usa HALF_UP na prévia de meio centavo antes de enviar o decimal informado', async () => {
  const user = userEvent.setup()
  const fetchMock = mockPortfolio({ assets: [], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos' && init?.method === 'POST'
      ? jsonResponse({ id: 13, ticker: 'TST3', tipoAtivo: 'ACAO' }, 201) : null })
  await screen.findByText('Sua carteira começa com o primeiro ativo')
  await user.click(screen.getByRole('button', { name: 'Adicionar manualmente' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByLabelText('Ticker ou identificador'), 'TST3')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço de compra/), '1.005')
  expect(within(dialog).getByText('Valor estimado da operação').parentElement).toHaveTextContent(/R\$\s*1,01/)
  await user.click(within(dialog).getByRole('button', { name: 'Adicionar à carteira' }))
  const posts = fetchMock.mock.calls.filter(([input, init]) => String(input).endsWith('/api/investimentos') && init?.method === 'POST')
  expect(posts).toHaveLength(1)
  expect(JSON.parse(String(posts[0][1]?.body))).toMatchObject({ quantidade: 1, precoMedio: 1.005 })
})

it('compra manual projeta meio centavo com HALF_UP sem confundir cotação com preço informado', async () => {
  const user = userEvent.setup()
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? jsonResponse(confirmedMovement({ price: 1.005 }), 201) : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '1.005')
  expect(within(dialog).getByText('Valor da operação').parentElement).toHaveTextContent(/R\$\s*1,01/)
  expect(within(dialog).getByText(/sem notação científica/)).toBeInTheDocument()
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(movementPosts(fetchMock)).toHaveLength(1)
  expect(JSON.parse(String(movementPosts(fetchMock)[0][1]?.body))).toMatchObject({ quantidade: 1, precoUnitario: 1.005 })
})

it('registro confirmado pausa ações durante atualização e falha não faz dados antigos parecerem atuais', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  let summaryRequests = 0
  const updated = { ...quoted, quantidade: 3, valorAtual: 135, valorInvestido: 120 }
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) => {
    if (url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST') return jsonResponse(confirmedMovement(), 201)
    if (url.pathname === '/api/carteira/resumo' && ++summaryRequests === 2) return pending
    if (url.pathname === '/api/carteira/resumo' && summaryRequests === 3) return jsonResponse({ ...summary, valorAtualInvestimentos: 135 })
    if (url.pathname === '/api/investimentos' && summaryRequests >= 2) return jsonResponse([updated])
    return null
  } })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  await screen.findByText(/Atualizando a carteira. Os dados abaixo podem estar desatualizados/)
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeDisabled()
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Vender' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Analisar carteira' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)

  await act(async () => {
    release(jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Resumo temporariamente indisponível' }, 503))
    await pending
  })
  const alert = await screen.findByRole('alert')
  expect(alert).toHaveTextContent('Os dados abaixo são da última leitura confirmada; ações pausadas')
  expect(assetRow('TST3')).toHaveTextContent(/R\$\s*90,00/)
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeDisabled()
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Vender' })).toBeDisabled()
  await user.click(within(alert).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeEnabled())
  expect(assetRow('TST3')).toHaveTextContent(/R\$\s*135,00/)
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(movementPosts(fetchMock)).toHaveLength(1)
})

it('falha da escrita mantém o formulário e a chave idempotente para repetir a mesma operação', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? ++attempts === 1
        ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Registro não confirmado' }, 503)
        : jsonResponse(confirmedMovement({ type: 'VENDA', price: 41 }), 201)
      : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Vender' }))
  const dialog = screen.getByRole('dialog')
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  expect(priceInput).toHaveValue(null)
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(priceInput, '41')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Registro não confirmado')
  expect(within(dialog).getByLabelText(/Preço unitário informado/)).toHaveValue(41)
  await waitFor(() => expect(fetchMock.mock.calls.filter(([input]) => String(input).includes('/api/carteira/resumo'))).toHaveLength(2))
  expect(within(dialog).getByRole('spinbutton', { name: 'Quantidade' })).toBeDisabled()
  expect(within(dialog).getByRole('button', { name: 'Confirmar operação' })).toBeEnabled()
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  await waitFor(() => expect(movementPosts(fetchMock)).toHaveLength(2))
  const firstKey = new Headers(movementPosts(fetchMock)[0][1]?.headers).get('Idempotency-Key')
  const secondKey = new Headers(movementPosts(fetchMock)[1][1]?.headers).get('Idempotency-Key')
  expect(firstKey).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(secondKey).toBe(firstKey)
  expect(JSON.parse(String(movementPosts(fetchMock)[0][1]?.body))).toEqual(JSON.parse(String(movementPosts(fetchMock)[1][1]?.body)))
})

it.each([
  { reason: 'ID ausente', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, id: null }) },
  { reason: 'tipo divergente', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, tipo: 'VENDA' }) },
  { reason: 'quantidade divergente', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, quantidade: 2 }) },
  { reason: 'preço divergente', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, precoUnitario: 43 }) },
  { reason: 'conta divergente', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, contaId: 6 }) },
  { reason: 'total fracionário', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, valorTotal: 42.001 }) },
  { reason: 'total diferente do produto', corrupt: (movement: ReturnType<typeof confirmedMovement>) => ({ ...movement, valorTotal: 43 }) },
])('resposta manual 2xx com $reason não confirma e retry mantém o POST original', async ({ corrupt }) => {
  const user = userEvent.setup()
  const confirmed = confirmedMovement()
  let writes = 0
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? jsonResponse(++writes === 1 ? corrupt(confirmed) : confirmed, 201) : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('A operação pode ter ocorrido')
  await waitFor(() => expect(fetchMock.mock.calls.filter(([input]) => String(input).includes('/api/carteira/resumo'))).toHaveLength(2))
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(within(dialog).getByRole('spinbutton', { name: 'Quantidade' })).toBeDisabled()
  expect(within(dialog).getByRole('button', { name: 'Vender' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const posts = movementPosts(fetchMock).map(postRequest)
  expect(posts).toHaveLength(2)
  expect(posts[0].key).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(posts[1]).toEqual(posts[0])
})

it.each([
  { reason: 'ticker divergente', corrupt: (position: { id: number; ticker: string; tipoAtivo: TipoAtivo }) => ({ ...position, ticker: 'OUT4' }) },
  { reason: 'ID ausente', corrupt: (position: { id: number; ticker: string; tipoAtivo: TipoAtivo }) => ({ ...position, id: null }) },
  { reason: 'tipo divergente', corrupt: (position: { id: number; ticker: string; tipoAtivo: TipoAtivo }) => ({ ...position, tipoAtivo: 'FII' }) },
])('criação manual 2xx com $reason preserva o POST original mesmo se a reconsulta mostrar a posição', async ({ corrupt }) => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockPortfolio({ assets: [], accounts: [account], respond: (url, init) => {
    if (url.pathname === '/api/investimentos' && init?.method === 'POST') {
      const position = { id: 13, ticker: 'TST3', tipoAtivo: 'ACAO' as TipoAtivo }
      return jsonResponse(++writes === 1 ? corrupt(position) : position, 201)
    }
    if (url.pathname === '/api/investimentos' && writes > 0) return jsonResponse([{ ...quoted, id: 13 }])
    return null
  } })
  await screen.findByText('Sua carteira começa com o primeiro ativo')
  await user.click(screen.getByRole('button', { name: 'Adicionar manualmente' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByLabelText('Ticker ou identificador'), 'TST3')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço de compra/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Adicionar à carteira' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('A operação pode ter ocorrido')
  await waitFor(() => expect(assetRow('TST3')).toBeInTheDocument())
  expect(within(dialog).getByLabelText('Ticker ou identificador')).toBeDisabled()
  expect(within(dialog).getByRole('spinbutton', { name: 'Quantidade' })).toBeDisabled()
  expect(assetPosts(fetchMock)).toHaveLength(1)
  expect(movementPosts(fetchMock)).toHaveLength(0)
  await user.click(within(dialog).getByRole('button', { name: 'Adicionar à carteira' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const posts = assetPosts(fetchMock).map(postRequest)
  expect(posts).toHaveLength(2)
  expect(posts[0].key).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(posts[1]).toEqual(posts[0])
  expect(movementPosts(fetchMock)).toHaveLength(0)
})

it('422 explícito na criação inicial libera edição e muda a chave antes do novo POST', async () => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockPortfolio({ assets: [], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos' && init?.method === 'POST'
      ? ++writes === 1
        ? jsonResponse({ status: 422, erro: 'Dados inválidos', mensagem: 'Preço inválido' }, 422)
        : jsonResponse({ id: 13, ticker: 'TST3', tipoAtivo: 'ACAO' }, 201)
      : null })
  await screen.findByText('Sua carteira começa com o primeiro ativo')
  await user.click(screen.getByRole('button', { name: 'Adicionar manualmente' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByLabelText('Ticker ou identificador'), 'TST3')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  const priceInput = within(dialog).getByLabelText(/Preço de compra/)
  await user.type(priceInput, '41')
  await user.click(within(dialog).getByRole('button', { name: 'Adicionar à carteira' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Preço inválido')
  expect(within(dialog).getByLabelText('Ticker ou identificador')).toBeEnabled()
  expect(priceInput).toBeEnabled()
  await user.clear(priceInput)
  await user.type(priceInput, '42')
  await user.click(within(dialog).getByRole('button', { name: 'Adicionar à carteira' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const posts = assetPosts(fetchMock).map(postRequest)
  expect(posts).toHaveLength(2)
  expect(posts[0].key).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(posts[1].key).not.toBe(posts[0].key)
  expect(JSON.parse(posts[0].body)).toMatchObject({ ticker: 'TST3', precoMedio: 41 })
  expect(JSON.parse(posts[1].body)).toMatchObject({ ticker: 'TST3', precoMedio: 42 })
  expect(posts[1].endpoint).toBe(posts[0].endpoint)
})

it.each([
  { cause: 'erro 503', response: () => jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Registro não confirmado' }, 503) },
  { cause: 'conexão encerrada', response: () => Promise.reject(new Error('conexão encerrada')) },
])('$cause não gera segundo POST automático e permite retry manual com o mesmo corpo e chave', async ({ response }) => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? ++writes === 1 ? response() : jsonResponse(confirmedMovement(), 201) : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toBeInTheDocument()
  await waitFor(() => expect(fetchMock.mock.calls.filter(([input]) => String(input).includes('/api/carteira/resumo'))).toHaveLength(2))
  expect(movementPosts(fetchMock)).toHaveLength(1)
  expect(within(dialog).getByLabelText(/Preço unitário informado/)).toBeDisabled()
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const posts = movementPosts(fetchMock).map(postRequest)
  expect(posts).toHaveLength(2)
  expect(posts[0].key).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(posts[1]).toEqual(posts[0])
})

it('aviso manual persiste ao fechar o formulário, bloqueia ações e exige leitura e conferência', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  let summaries = 0
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) => {
    if (url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST') {
      return jsonResponse({ ...confirmedMovement(), id: null }, 201)
    }
    if (url.pathname === '/api/carteira/resumo' && ++summaries === 2) return pending
    return null
  } })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('A operação pode ter ocorrido')
  await user.click(within(dialog).getByRole('button', { name: 'Fechar' }))
  const warning = screen.getByText(/Uma gravação não confirmou seus dados/).closest('div')!
  expect(warning).toHaveTextContent('confira a conta e a posição')
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeDisabled()
  expect(within(warning).getByRole('button', { name: 'Já conferi os registros' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
  await act(async () => {
    release(jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Resumo indisponível' }, 503))
    await pending
  })
  const readError = await screen.findByText(/Os dados abaixo são da última leitura confirmada/)
  await user.click(within(readError.closest('div')!).getByRole('button', { name: 'Tentar novamente' }))
  await waitFor(() => expect(within(warning).getByRole('button', { name: 'Já conferi os registros' })).toBeEnabled())
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  await user.click(within(warning).getByRole('button', { name: 'Já conferi os registros' }))
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeEnabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
})

it('ao navegar e voltar, o aviso manual permanece por titular e não reenvia a tentativa antiga', async () => {
  const user = userEvent.setup()
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? jsonResponse({ ...confirmedMovement(), id: null }, 201) : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('A operação pode ter ocorrido')
  expect(movementPosts(fetchMock)).toHaveLength(1)
  cleanup()

  render(<MemoryRouter><AuthProvider><InvestmentsPage /></AuthProvider></MemoryRouter>)
  await screen.findByRole('table')
  const warning = screen.getByText(/Uma gravação não confirmou seus dados/).closest('div')!
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
  await user.click(within(warning).getByRole('button', { name: 'Já conferi os registros' }))
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeEnabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
})

it('pendência gerada no detalhe também bloqueia novas gravações na carteira', async () => {
  window.sessionStorage.setItem('investmind.investments.write-status.42', 'uncertain')
  const user = userEvent.setup()
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account] })
  await screen.findByRole('table')
  const warning = screen.getByText(/Uma gravação não confirmou seus dados/).closest('div')!
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(0)
  await user.click(within(warning).getByRole('button', { name: 'Já conferi os registros' }))
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeEnabled()
})

it('sair durante um POST pendente deixa marcador de risco até a resposta, sem repetir a escrita', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? pending : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(movementPosts(fetchMock)).toHaveLength(1)
  cleanup()

  render(<MemoryRouter><AuthProvider><InvestmentsPage /></AuthProvider></MemoryRouter>)
  await screen.findByRole('table')
  expect(screen.getByText(/ficou pendente nesta aba/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
  await act(async () => {
    release(jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Gravação incerta' }, 503))
    await pending
  })
  expect(screen.getByText(/ficou pendente nesta aba/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  expect(movementPosts(fetchMock)).toHaveLength(1)
})

it.each([400, 422])('erro explícito %i libera correção manual e usa nova chave', async (status) => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? ++writes === 1
        ? jsonResponse({ status, erro: 'Dados inválidos', mensagem: 'Preço inválido' }, status)
        : jsonResponse(confirmedMovement({ price: 45 }), 201)
      : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  await user.type(priceInput, '44')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Preço inválido')
  expect(priceInput).toBeEnabled()
  expect(within(dialog).getByRole('spinbutton', { name: 'Quantidade' })).toBeEnabled()
  expect(screen.queryByText(/Uma gravação não confirmou seus dados/)).not.toBeInTheDocument()
  await user.clear(priceInput)
  await user.type(priceInput, '45')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const posts = movementPosts(fetchMock).map(postRequest)
  expect(posts).toHaveLength(2)
  expect(posts[0].key).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  expect(posts[1].key).not.toBe(posts[0].key)
  expect(JSON.parse(posts[0].body)).toMatchObject({ precoUnitario: 44 })
  expect(JSON.parse(posts[1].body)).toMatchObject({ precoUnitario: 45 })
  expect(posts[1].endpoint).toBe(posts[0].endpoint)
})

it('422 depois de gravação incerta não apaga o aviso: nova chave exige conferência antes de corrigir', async () => {
  const user = userEvent.setup()
  let writes = 0
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) => {
    if (url.pathname !== '/api/investimentos/1/movimentacoes' || init?.method !== 'POST') return null
    writes++
    if (writes === 1) return jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Sem confirmação' }, 503)
    if (writes === 2) return jsonResponse({ status: 422, erro: 'Dados inválidos', mensagem: 'Corrija o preço' }, 422)
    return jsonResponse(confirmedMovement({ price: 45 }), 201)
  } })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  const priceInput = within(dialog).getByLabelText(/Preço unitário informado/)
  await user.type(priceInput, '44')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Sem confirmação')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Corrija o preço')
  expect(priceInput).toBeEnabled()
  expect(within(dialog).getByRole('button', { name: 'Confirmar operação' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Adicionar manualmente' })).toBeDisabled()
  const acknowledgement = within(dialog).getByRole('button', { name: 'Já conferi os registros' })
  await waitFor(() => expect(acknowledgement).toBeEnabled())
  expect(movementPosts(fetchMock)).toHaveLength(2)
  await user.click(acknowledgement)
  await user.clear(priceInput)
  await user.type(priceInput, '45')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const posts = movementPosts(fetchMock).map(postRequest)
  expect(posts).toHaveLength(3)
  expect(posts[1]).toEqual(posts[0])
  expect(posts[2].key).not.toBe(posts[0].key)
  expect(JSON.parse(posts[2].body)).toMatchObject({ precoUnitario: 45 })
})

it('enquanto a gravação não responde, não fecha o formulário nem envia a operação duas vezes', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const pending = new Promise<Response>((resolve) => { release = resolve })
  const fetchMock = mockPortfolio({ assets: [quoted], accounts: [account], respond: (url, init) =>
    url.pathname === '/api/investimentos/1/movimentacoes' && init?.method === 'POST'
      ? pending : null })
  await screen.findByRole('table')
  await user.click(within(assetRow('TST3')).getByRole('button', { name: 'Comprar' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByRole('spinbutton', { name: 'Quantidade' }), '1')
  await user.type(within(dialog).getByLabelText(/Preço unitário informado/), '42')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar operação' }))
  expect(within(dialog).getByRole('button', { name: /Confirmando/ })).toBeDisabled()
  expect(within(dialog).getByRole('button', { name: 'Cancelar' })).toBeDisabled()
  await user.click(within(dialog).getByRole('button', { name: 'Fechar' }))
  expect(screen.getByRole('dialog')).toBeInTheDocument()
  expect(movementPosts(fetchMock)).toHaveLength(1)

  await act(async () => { release(jsonResponse(confirmedMovement(), 201)); await pending })
  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(movementPosts(fetchMock)).toHaveLength(1)
})
