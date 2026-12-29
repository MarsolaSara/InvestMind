import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import type { CompraCartao, Fatura } from '../api/finance'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'
import { CardsPage } from './CardsPage'

// Dados sintéticos restritos aos mocks de teste.
const card = { id: 7, nome: 'Cartão de teste', instituicao: null, finalCartao: '1234',
  limiteTotal: 1000, limiteUtilizado: 100, limiteDisponivel: 900,
  diaFechamento: 5, diaVencimento: 12, contaPagamentoPadraoId: 3,
  incluirPatrimonio: true, status: 'ATIVO' }
const account = { id: 3, nome: 'Conta de teste', saldoAtual: 500 }

function invoice(id: number, status: Fatura['status'] = 'ABERTA'): Fatura {
  return { id, cartaoId: 7, cartaoNome: `Cartão ${id}`, ano: 2026,
    mes: (id % 12) + 1, dataFechamento: '2026-12-05', dataVencimento: '2026-12-12',
    valorTotal: 10, status, parcelas: [{ id: id + 100, numeroParcela: 1, totalParcelas: 1,
      valor: 10, dataVencimento: '2026-12-12', faturaId: id, status: 'PENDENTE' }] }
}

const firstPage = Array.from({ length: 25 }, (_, index) => invoice(index + 1))

function purchase(id: number, cartaoId = 7): CompraCartao {
  return { id, cartaoId, cartaoNome: `Cartão ${cartaoId}`, descricao: `Compra ${id}`,
    categoria: 'ALIMENTACAO', valorTotal: 10, dataCompra: '2026-12-05', quantidadeParcelas: 1,
    status: 'ATIVA', parcelas: [] }
}

const firstPurchasePage = Array.from({ length: 25 }, (_, index) => purchase(25 - index, index % 2 ? 8 : 7))

function pageResponse<T>(items: T[], page: number, hasNext: boolean, headers: Record<string, string> = {}) {
  return new Response(JSON.stringify(items), { headers: {
    'Content-Type': 'application/json', 'X-Page-Number': String(page),
    'X-Page-Size': '25', 'X-Has-Next': String(hasNext), ...headers,
  } })
}

type Respond = (url: URL) => Response | Promise<Response>

function mockApi(handlers: {
  invoices?: Respond
  summary?: Respond
  purchases?: Respond
  purchaseCancellation?: Respond
  payment?: Respond
  purchaseCreation?: Respond
  cards?: Respond
}) {
  const fetchMock = vi.fn<typeof fetch>((input, options) => {
    const url = new URL(String(input), 'http://localhost')
    if (url.pathname === '/api/faturas-cartao/resumo') {
      return Promise.resolve(handlers.summary?.(url) ?? jsonResponse({ quantidade: 26, valorTotal: 260 }))
    }
    if (url.pathname === '/api/faturas-cartao') {
      return Promise.resolve(handlers.invoices?.(url) ?? (url.searchParams.get('pagina') === '0'
        ? pageResponse(firstPage, 0, true) : pageResponse([invoice(26)], 1, false)))
    }
    if (url.pathname.startsWith('/api/faturas-cartao/') && options?.method === 'POST') {
      return Promise.resolve(handlers.payment?.(url) ?? jsonResponse({ id: 90 }, 201))
    }
    if (url.pathname === '/api/cartoes') return Promise.resolve(handlers.cards?.(url) ?? jsonResponse([card]))
    if (url.pathname === '/api/contas') return Promise.resolve(jsonResponse([account]))
    if (url.pathname === '/api/compras-cartao' && options?.method === 'POST') {
      return Promise.resolve(handlers.purchaseCreation?.(url) ?? jsonResponse({ id: 91 }, 201))
    }
    if (url.pathname.startsWith('/api/compras-cartao/') && options?.method === 'DELETE') {
      return Promise.resolve(handlers.purchaseCancellation?.(url) ?? new Response(null, { status: 204 }))
    }
    if (url.pathname === '/api/compras-cartao') {
      return Promise.resolve(handlers.purchases?.(url) ?? pageResponse([], 0, false))
    }
    throw new Error(`Rota inesperada: ${url.pathname}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage() {
  storeToken(createTestToken())
  render(<MemoryRouter><AuthProvider><CardsPage /></AuthProvider></MemoryRouter>)
}

type FetchMock = ReturnType<typeof vi.fn<typeof fetch>>
function calls(fetchMock: FetchMock, path: string) {
  return fetchMock.mock.calls.map(([input]) => String(input))
    .filter((url) => new URL(url, 'http://localhost').pathname === path)
}

function getCalls(fetchMock: FetchMock, path: string) {
  return fetchMock.mock.calls.filter(([input, options]) =>
    new URL(String(input), 'http://localhost').pathname === path && options?.method === 'GET')
}

it('mantém total e contagem globais ao navegar entre páginas de faturas', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({})
  renderPage()
  const toolbar = screen.getByText('Em aberto').closest<HTMLElement>('.toolbar-summary')!
  expect(await within(toolbar).findByText(/R\$\s*260,00/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Faturas/ })).toHaveTextContent('26')
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(0)

  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  expect(await screen.findByText('Cartão 1')).toBeInTheDocument()
  const nav = () => screen.getByRole('navigation', { name: 'Páginas de faturas' })
  expect(within(nav()).getByText('Página 1')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/faturas-cartao')[0]).toContain('pagina=0&tamanho=25')
  await user.click(within(nav()).getByRole('button', { name: 'Próxima' }))

  expect(await screen.findByText('Cartão 26')).toBeInTheDocument()
  expect(screen.queryByText('Cartão 1')).not.toBeInTheDocument()
  expect(within(nav()).getByText('Página 2')).toBeInTheDocument()
  expect(within(nav()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(within(toolbar).getByText(/R\$\s*260,00/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Faturas/ })).toHaveTextContent('26')
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(1)
  expect(calls(fetchMock, '/api/cartoes')).toHaveLength(1)
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(1)
})

it('mostra resumo indisponível sem zero falso e recupera apenas o agregado', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ summary: () => ++attempts === 1
    ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Resumo indisponível' }, 503)
    : jsonResponse({ quantidade: 26, valorTotal: 260 }) })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  expect(await screen.findByText('Cartão 1')).toBeInTheDocument()
  const toolbar = screen.getByText('Em aberto').closest<HTMLElement>('.toolbar-summary')!
  expect(await within(toolbar).findByText('Indisponível')).toBeInTheDocument()
  expect(within(toolbar).queryByText(/R\$\s*0,00/)).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Faturas/ })).not.toHaveTextContent('26')
  await user.click(within(toolbar).getByRole('button', { name: 'Tentar novamente' }))

  expect(await within(toolbar).findByText(/R\$\s*260,00/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Faturas/ })).toHaveTextContent('26')
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(1)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(2)
})

it('não usa totais malformados como zero e permite retry', async () => {
  const user = userEvent.setup()
  let attempts = 0
  mockApi({ summary: () => ++attempts === 1
    ? jsonResponse({ quantidade: null, valorTotal: null })
    : jsonResponse({ quantidade: 0, valorTotal: 0 }) })
  renderPage()
  const toolbar = screen.getByText('Em aberto').closest<HTMLElement>('.toolbar-summary')!
  expect(await within(toolbar).findByText('Indisponível')).toBeInTheDocument()
  await user.click(within(toolbar).getByRole('button', { name: 'Tentar novamente' }))
  expect(await within(toolbar).findByText(/R\$\s*0,00/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Faturas/ })).toHaveTextContent('0')
})

it('resposta sem corpo do resumo não quebra cartões e permanece indisponível', async () => {
  mockApi({ summary: () => new Response(null, { status: 204 }) })
  renderPage()

  expect(await screen.findByText('Cartão de teste')).toBeInTheDocument()
  const toolbar = screen.getByText('Em aberto').closest<HTMLElement>('.toolbar-summary')!
  expect(await within(toolbar).findByText('Indisponível')).toBeInTheDocument()
  expect(within(toolbar).getByRole('button', { name: 'Tentar novamente' })).toBeInTheDocument()
  expect(within(toolbar).queryByText(/R\$\s*0,00/)).not.toBeInTheDocument()
})

it('headers inválidos dão erro com retry na lista, mas não apagam o resumo global', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ invoices: () => ++attempts === 1
    ? jsonResponse([]) : pageResponse(firstPage, 0, true) })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  expect(await screen.findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma fatura gerada')).not.toBeInTheDocument()
  expect(screen.getByText(/R\$\s*260,00/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Tentar novamente' }))

  expect(await screen.findByText('Cartão 1')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(1)
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(2)
})

it('paga fatura na segunda página com seu valor real, atualiza o agregado sem voltar à primeira', async () => {
  const user = userEvent.setup()
  let paid = false
  const fetchMock = mockApi({
    invoices: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(firstPage, 0, true)
      : pageResponse([invoice(26, paid ? 'PAGA' : 'ABERTA')], 1, false),
    summary: () => jsonResponse({ quantidade: paid ? 25 : 26, valorTotal: paid ? 250 : 260 }),
    payment: (url) => {
      expect(url.pathname).toBe('/api/faturas-cartao/26/pagamentos')
      paid = true
      return jsonResponse({ id: 90 }, 201)
    },
  })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await screen.findByText('Cartão 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Cartão 26')
  await user.click(screen.getByRole('button', { name: 'Pagar fatura' }))
  const dialog = screen.getByRole('dialog', { name: 'Pagar fatura' })
  expect(within(dialog).getByText(/Valor: R\$\s*10,00/)).toBeInTheDocument()
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar pagamento' }))

  expect(await screen.findByText('Cartão 26')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de faturas' })).toHaveTextContent('Página 2')
  expect(await within(screen.getByText('Em aberto').closest<HTMLElement>('.toolbar-summary')!).findByText(/R\$\s*250,00/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Faturas/ })).toHaveTextContent('25')
  expect(screen.queryByRole('button', { name: 'Pagar fatura' })).not.toBeInTheDocument()
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(3)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(2)
})

it('falha em compras não bloqueia faturas e resposta tardia de outra página não substitui a atual', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const oldPage = new Promise<Response>((resolve) => { release = resolve })
  let secondPageAttempts = 0
  const fetchMock = mockApi({
    purchases: () => jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Compras indisponíveis' }, 503),
    invoices: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(firstPage, 0, true)
      : ++secondPageAttempts === 1 ? oldPage : pageResponse([invoice(26)], 1, false),
  })
  renderPage()
  expect(await screen.findByText('Compras indisponíveis')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await screen.findByText('Cartão 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(2))
  await user.click(screen.getByRole('button', { name: /Meus cartões/ }))
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  expect(await screen.findByText('Cartão 26')).toBeInTheDocument()

  await act(async () => { release(pageResponse([invoice(99)], 1, false)); await oldPage })
  expect(screen.getByText('Cartão 26')).toBeInTheDocument()
  expect(screen.queryByText('Cartão 99')).not.toBeInTheDocument()
})

it('primeira página realmente vazia mostra estado vazio e não um valor inventado', async () => {
  const user = userEvent.setup()
  mockApi({ invoices: () => pageResponse([], 0, false),
    summary: () => jsonResponse({ quantidade: 0, valorTotal: 0 }) })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  expect(await screen.findByText('Nenhuma fatura gerada')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de faturas' })).toHaveTextContent('Página 1')
  expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(await screen.findByText(/R\$\s*0,00/)).toBeInTheDocument()
})

it('pagamento rejeitado mantém fatura e resumo sem marcar a operação como concluída', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ payment: () => jsonResponse({
    status: 503, erro: 'Falha', mensagem: 'Pagamento indisponível',
  }, 503) })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await screen.findByText('Cartão 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Cartão 26')
  await user.click(screen.getByRole('button', { name: 'Pagar fatura' }))
  const dialog = screen.getByRole('dialog', { name: 'Pagar fatura' })
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar pagamento' }))

  expect(await within(dialog).findByText('Pagamento indisponível')).toBeInTheDocument()
  expect(screen.getByText('Cartão 26')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de faturas' })).toHaveTextContent('Página 2')
  expect(screen.getByText(/R\$\s*260,00/)).toBeInTheDocument()
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(1)
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(2)
})

it('nova compra reinicia faturas na página inicial e atualiza o resumo', async () => {
  const user = userEvent.setup()
  let created = false
  const fetchMock = mockApi({
    summary: () => jsonResponse({ quantidade: created ? 27 : 26, valorTotal: created ? 270 : 260 }),
    invoices: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(created ? [invoice(27), ...firstPage.slice(0, 24)] : firstPage, 0, true)
      : pageResponse([invoice(26)], 1, false),
    purchaseCreation: () => { created = true; return jsonResponse({ id: 91 }, 201) },
  })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await screen.findByText('Cartão 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Cartão 26')
  await user.click(screen.getByRole('button', { name: 'Nova compra' }))
  const dialog = screen.getByRole('dialog', { name: 'Registrar compra' })
  await user.type(within(dialog).getByRole('textbox', { name: 'Descrição' }), 'Compra nova')
  await user.type(within(dialog).getByRole('spinbutton', { name: /Valor total/ }), '10')
  await user.click(within(dialog).getByRole('button', { name: 'Registrar compra' }))

  expect(await screen.findByText('Cartão 27')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de faturas' })).toHaveTextContent('Página 1')
  expect(await screen.findByText(/R\$\s*270,00/)).toBeInTheDocument()
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(3)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(2)
})

it('página posterior vazia recua sem declarar inexistência de faturas', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ invoices: (url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPage, 0, true) : pageResponse([], 1, false) })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await screen.findByText('Cartão 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))

  await waitFor(() => expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(3))
  expect(await screen.findByText('Cartão 1')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de faturas' })).toHaveTextContent('Página 1')
  expect(screen.queryByText('Nenhuma fatura gerada')).not.toBeInTheDocument()
})

it('falha em cartões não oculta faturas nem expõe pagamento sem contas carregadas', async () => {
  const user = userEvent.setup()
  mockApi({ cards: () => jsonResponse({
    status: 503, erro: 'Falha', mensagem: 'Cartões indisponíveis',
  }, 503) })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))

  expect(await screen.findByText('Cartão 1')).toBeInTheDocument()
  expect(screen.getByText(/R\$\s*260,00/)).toBeInTheDocument()
  expect(screen.getAllByRole('button', { name: 'Pagar fatura' })[0]).toBeDisabled()
  expect(screen.getByText('Cartões indisponíveis')).toBeInTheDocument()
})

it('pagina compras globais entre cartões sem carregar a listagem legada nem recarregar faturas', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ purchases: (url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPurchasePage, 0, true) : pageResponse([purchase(26, 8)], 1, false) })
  renderPage()
  expect(await screen.findByText('Compra 25')).toBeInTheDocument()
  expect(screen.getByText('Compra 24')).toBeInTheDocument()
  const nav = () => screen.getByRole('navigation', { name: 'Páginas de compras' })
  expect(within(nav()).getByText('Página 1')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/compras-cartao')[0]).toContain('pagina=0&tamanho=25')
  expect(calls(fetchMock, '/api/compras-cartao')[0]).not.toContain('cartaoId=')
  await user.click(within(nav()).getByRole('button', { name: 'Próxima' }))

  expect(await screen.findByText('Compra 26')).toBeInTheDocument()
  expect(screen.queryByText('Compra 25')).not.toBeInTheDocument()
  expect(within(nav()).getByText('Página 2')).toBeInTheDocument()
  expect(within(nav()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(2)
  expect(calls(fetchMock, '/api/faturas-cartao')).toHaveLength(0)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(1)
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await screen.findByText('Cartão 1')
  await user.click(screen.getByRole('button', { name: /Meus cartões/ }))
  expect(await screen.findByText('Compra 26')).toBeInTheDocument()
  expect(within(nav()).getByText('Página 2')).toBeInTheDocument()
})

it('lista global permanece acessível se nenhum cartão ativo for retornado', async () => {
  const fetchMock = mockApi({ cards: () => jsonResponse([]),
    purchases: () => pageResponse([purchase(90, 8)], 0, false) })
  renderPage()

  expect(await screen.findByText('Nenhum cartão ativo')).toBeInTheDocument()
  expect(await screen.findByText('Compra 90')).toBeInTheDocument()
  expect(screen.getByText('Cartão 8')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Nova compra' })).toBeDisabled()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(1)
})

it('falha na lista de cartões não esconde o histórico global disponível', async () => {
  const fetchMock = mockApi({
    cards: () => jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Cartões indisponíveis' }, 503),
    purchases: () => pageResponse([purchase(90, 8)], 0, false),
  })
  renderPage()

  expect(await screen.findByText('Cartões indisponíveis')).toBeInTheDocument()
  expect(await screen.findByText('Compra 90')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma compra registrada')).not.toBeInTheDocument()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(1)
})

it('headers ausentes não viram histórico vazio; retry recarrega só compras', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ purchases: () => ++attempts === 1
    ? jsonResponse([]) : pageResponse(firstPurchasePage, 0, true) })
  renderPage()
  expect(await screen.findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma compra registrada')).not.toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Tentar novamente' }))

  expect(await screen.findByText('Compra 25')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(2)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(1)
  expect(calls(fetchMock, '/api/cartoes')).toHaveLength(1)
})

it('falha da lista de compras não impede faturas e retry preserva a página', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ purchases: (url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPurchasePage, 0, true)
    : ++attempts === 1
      ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Histórico indisponível' }, 503)
      : pageResponse([purchase(26)], 1, false) })
  renderPage()
  await screen.findByText('Compra 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  expect(await screen.findByText('Histórico indisponível')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma compra registrada')).not.toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Tentar novamente' }))
  expect(await screen.findByText('Compra 26')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  expect(await screen.findByText('Cartão 1')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /Meus cartões/ }))
  expect(await screen.findByText('Compra 26')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de compras' })).toHaveTextContent('Página 2')
  expect(getCalls(fetchMock, '/api/compras-cartao')).toHaveLength(4)
})

it('cancelar única compra da última página recua e atualiza os outros dados', async () => {
  const user = userEvent.setup()
  let cancelled = false
  const fetchMock = mockApi({
    purchases: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(firstPurchasePage, 0, !cancelled)
      : pageResponse(cancelled ? [] : [purchase(26)], 1, false),
    purchaseCancellation: (url) => {
      expect(url.pathname).toBe('/api/compras-cartao/26')
      cancelled = true
      return new Response(null, { status: 204 })
    },
  })
  renderPage()
  await screen.findByText('Compra 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  const row = (await screen.findByText('Compra 26')).closest('tr')!
  await user.click(within(row).getByRole('button', { name: 'Cancelar compra' }))

  expect(await screen.findByText('Compra 25')).toBeInTheDocument()
  expect(screen.queryByText('Compra 26')).not.toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de compras' })).toHaveTextContent('Página 1')
  expect(screen.queryByText('Nenhuma compra registrada')).not.toBeInTheDocument()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(4)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(2)
})

it('cancelamento rejeitado conserva compra e não recarrega nenhuma fonte', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({
    purchases: () => pageResponse([purchase(26)], 0, false),
    purchaseCancellation: () => jsonResponse({
      status: 409, erro: 'Falha', mensagem: 'Compra não pode ser cancelada',
    }, 409),
  })
  renderPage()
  const row = (await screen.findByText('Compra 26')).closest('tr')!
  await user.click(within(row).getByRole('button', { name: 'Cancelar compra' }))

  expect(await screen.findByText('Compra não pode ser cancelada')).toBeInTheDocument()
  expect(screen.getByText('Compra 26')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(1)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(1)
})

it('criar compra retorna à primeira página de compras e carrega a nova linha', async () => {
  const user = userEvent.setup()
  let created = false
  const fetchMock = mockApi({
    purchases: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(created ? [purchase(91), ...firstPurchasePage.slice(0, 24)] : firstPurchasePage, 0, true)
      : pageResponse([purchase(26)], 1, false),
    purchaseCreation: () => { created = true; return jsonResponse({ id: 91 }, 201) },
  })
  renderPage()
  await screen.findByText('Compra 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Compra 26')
  await user.click(screen.getByRole('button', { name: 'Nova compra' }))
  const dialog = screen.getByRole('dialog', { name: 'Registrar compra' })
  await user.type(within(dialog).getByRole('textbox', { name: 'Descrição' }), 'Compra nova')
  await user.type(within(dialog).getByRole('spinbutton', { name: /Valor total/ }), '10')
  await user.click(within(dialog).getByRole('button', { name: 'Registrar compra' }))

  expect(await screen.findByText('Compra 91')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de compras' })).toHaveTextContent('Página 1')
  expect(getCalls(fetchMock, '/api/compras-cartao')).toHaveLength(3)
  expect(calls(fetchMock, '/api/faturas-cartao/resumo')).toHaveLength(2)
})

it('página posterior vazia recua; primeira vazia confirma ausência de compras', async () => {
  const user = userEvent.setup()
  let hasPurchases = true
  const fetchMock = mockApi({ purchases: (url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(hasPurchases ? firstPurchasePage : [], 0, hasPurchases)
    : pageResponse([], 1, false) })
  renderPage()
  await screen.findByText('Compra 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  expect(await screen.findByText('Compra 25')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de compras' })).toHaveTextContent('Página 1')
  expect(screen.queryByText('Nenhuma compra registrada')).not.toBeInTheDocument()
  hasPurchases = false
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await user.click(screen.getByRole('button', { name: /Meus cartões/ }))
  expect(await screen.findByText('Nenhuma compra registrada')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(4)
})

it('resposta atrasada de página desmontada não sobrescreve o histórico atual', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const stalePage = new Promise<Response>((resolve) => { release = resolve })
  let requestsForSecondPage = 0
  const fetchMock = mockApi({ purchases: (url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPurchasePage, 0, true)
    : ++requestsForSecondPage === 1 ? stalePage : pageResponse([purchase(26)], 1, false) })
  renderPage()
  await screen.findByText('Compra 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(calls(fetchMock, '/api/compras-cartao')).toHaveLength(2))
  await user.click(screen.getByRole('button', { name: /Faturas/ }))
  await user.click(screen.getByRole('button', { name: /Meus cartões/ }))
  expect(await screen.findByText('Compra 26')).toBeInTheDocument()

  await act(async () => { release(pageResponse([purchase(99)], 1, false)); await stalePage })
  expect(screen.getByText('Compra 26')).toBeInTheDocument()
  expect(screen.queryByText('Compra 99')).not.toBeInTheDocument()
})
