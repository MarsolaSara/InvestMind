import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import type { Lancamento } from '../api/finance'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse, noContentResponse } from '../test/helpers'
import { TransactionsPage } from './TransactionsPage'

// Os valores e nomes abaixo existem apenas no mock dos testes.
const account = { id: 1, nome: 'Conta de teste', tipo: 'CORRENTE', saldoAtual: 100 }
const summary = { receitas: 200, despesas: 30, investimentoLiquido: 0, saldoLivre: 170 }
const transfer = { id: 10, contaOrigemNome: 'Origem', contaDestinoNome: 'Destino',
  descricao: 'Transferência de teste', dataTransferencia: '2026-12-08', valor: 5, status: 'EFETIVADA' }
const recurrence = { id: 11, contaNome: 'Conta de teste', tipo: 'DESPESA',
  descricao: 'Recorrência de teste', diaDoMes: 8, proximaDataGeracao: '2026-12-08',
  valor: 3, ativa: true }

function transaction(id: number): Lancamento {
  return { id, contaId: 1, contaNome: 'Conta de teste', tipo: 'DESPESA',
    categoria: 'ALIMENTACAO', descricao: `Lançamento ${id}`, valor: 10,
    dataLancamento: '2026-12-08', status: 'EFETIVADO', origem: 'MANUAL' }
}

const firstPage = Array.from({ length: 25 }, (_, index) => transaction(index + 1))

function pageResponse<T>(items: T[], page: number, hasNext: boolean, headers: Record<string, string> = {}) {
  return new Response(JSON.stringify(items), { headers: {
    'Content-Type': 'application/json', 'X-Page-Number': String(page),
    'X-Page-Size': '25', 'X-Has-Next': String(hasNext), ...headers,
  } })
}

type MockResponse = (url: URL) => Promise<Response> | Response
type MockMutation = (url: URL, options?: RequestInit) => Promise<Response> | Response

function mockApi(pageRequest: MockResponse, mutation?: MockMutation, transferOptions: {
  page?: MockResponse
  mutation?: MockMutation
  accounts?: Array<typeof account>
} = {}) {
  const fetchMock = vi.fn<typeof fetch>((input, options) => {
    const url = new URL(String(input), 'http://localhost')
    if (url.pathname === '/api/financeiro/lancamentos' && options?.method === 'POST') {
      return Promise.resolve(mutation?.(url, options) ?? jsonResponse(transaction(27)))
    }
    if (url.pathname.startsWith('/api/financeiro/lancamentos/') && options?.method === 'DELETE') {
      return Promise.resolve(mutation?.(url, options) ?? noContentResponse())
    }
    if (url.pathname === '/api/transferencias' && options?.method === 'POST') {
      return Promise.resolve(transferOptions.mutation?.(url, options) ?? jsonResponse(transfer))
    }
    if (url.pathname.startsWith('/api/transferencias/') && options?.method === 'DELETE') {
      return Promise.resolve(transferOptions.mutation?.(url, options) ?? noContentResponse())
    }
    if (url.pathname === '/api/financeiro/lancamentos') return Promise.resolve(pageRequest(url))
    if (url.pathname === '/api/contas') return Promise.resolve(jsonResponse(transferOptions.accounts ?? [account]))
    if (url.pathname === '/api/financeiro/resumo') return Promise.resolve(jsonResponse(summary))
    if (url.pathname === '/api/transferencias') {
      return Promise.resolve(transferOptions.page?.(url)
        ?? pageResponse([transfer], Number(url.searchParams.get('pagina')), false))
    }
    if (url.pathname === '/api/recorrencias') return Promise.resolve(jsonResponse([recurrence]))
    throw new Error(`Rota inesperada: ${url.pathname}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage() {
  storeToken(createTestToken())
  render(<MemoryRouter><AuthProvider><TransactionsPage /></AuthProvider></MemoryRouter>)
}

function pageCalls(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return fetchMock.mock.calls.map(([input]) => String(input))
    .filter((url) => url.includes('/api/financeiro/lancamentos?'))
}

function lastPageCall(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return pageCalls(fetchMock).slice(-1)[0]
}

it('navega de 25 em 25 sem inventar total e mantém transferências e recorrências', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi((url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPage, 0, true) : pageResponse([transaction(26)], 1, false))
  renderPage()

  expect(await screen.findByText('Lançamento 1')).toBeInTheDocument()
  const pagination = () => screen.getByRole('navigation', { name: 'Páginas de lançamentos' })
  expect(within(pagination()).getByText('Página 1')).toBeInTheDocument()
  expect(within(pagination()).getByRole('button', { name: 'Anterior' })).toBeDisabled()
  expect(pageCalls(fetchMock)[0]).toContain('pagina=0&tamanho=25')
  await user.click(within(pagination()).getByRole('button', { name: 'Próxima' }))

  expect(await screen.findByText('Lançamento 26')).toBeInTheDocument()
  expect(screen.queryByText('Lançamento 1')).not.toBeInTheDocument()
  expect(within(pagination()).getByText('Página 2')).toBeInTheDocument()
  expect(within(pagination()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(pageCalls(fetchMock)).toHaveLength(2)
  expect(fetchMock).toHaveBeenCalledTimes(5) // 3 fontes fixas + 2 páginas

  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  expect(screen.getByText('Transferência de teste')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Recorrências', pressed: false }))
  expect(screen.getByText('Recorrência de teste')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Lançamentos', pressed: false }))
  expect(await screen.findByText('Lançamento 26')).toBeInTheDocument()
  expect(within(pagination()).getByText('Página 2')).toBeInTheDocument()
  expect(pageCalls(fetchMock)).toHaveLength(3) // monta apenas a aba visitada
})

it('reinicia na página zero ao mudar a competência, sem mostrar dados do mês anterior', async () => {
  const user = userEvent.setup()
  const current = new Date()
  const previous = new Date(current.getFullYear(), current.getMonth() - 1, 1)
  const fetchMock = mockApi((url) => {
    if (Number(url.searchParams.get('mes')) === previous.getMonth() + 1
      && Number(url.searchParams.get('ano')) === previous.getFullYear()) {
      return pageResponse([transaction(90)], 0, false)
    }
    return url.searchParams.get('pagina') === '0'
      ? pageResponse(firstPage, 0, true) : pageResponse([transaction(26)], 1, false)
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Lançamento 26')
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))

  expect(await screen.findByText('Lançamento 90')).toBeInTheDocument()
  expect(screen.queryByText('Lançamento 26')).not.toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(lastPageCall(fetchMock)).toContain(`ano=${previous.getFullYear()}&mes=${previous.getMonth() + 1}&pagina=0&tamanho=25`)
})

it('trata headers inválidos como erro e recupera apenas lançamentos por retry', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi((url) => {
    if (url.searchParams.get('pagina') === '0') return pageResponse(firstPage, 0, true)
    return ++attempts === 1
      ? pageResponse([transaction(26)], 1, false, { 'X-Page-Number': '0' })
      : pageResponse([transaction(26)], 1, false)
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))

  expect(await screen.findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(screen.queryByText('Lançamento 1')).not.toBeInTheDocument()
  expect(screen.queryByText('Nenhum lançamento neste mês')).not.toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Tentar novamente' }))
  expect(await screen.findByText('Lançamento 26')).toBeInTheDocument()
  expect(screen.getByText('Página 2')).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(6)
})

it('volta à página anterior após excluir o último item da última página', async () => {
  const user = userEvent.setup()
  let deleted = false
  const fetchMock = mockApi((url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPage, 0, !deleted)
    : pageResponse(deleted ? [] : [transaction(26)], 1, false), () => {
    deleted = true
    return noContentResponse()
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Lançamento 26')
  await user.click(screen.getByRole('button', { name: 'Excluir lançamento' }))

  expect(await screen.findByText('Lançamento 1')).toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(screen.queryByText('Nenhum lançamento neste mês')).not.toBeInTheDocument()
  expect(lastPageCall(fetchMock)).toContain('pagina=0&tamanho=25')
})

it('retorna à página inicial e atualiza após cadastrar um lançamento', async () => {
  const user = userEvent.setup()
  let created = false
  const fetchMock = mockApi((url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(created ? [transaction(27), ...firstPage.slice(0, 24)] : firstPage, 0, true)
    : pageResponse([transaction(26)], 1, false), (_url, options) => {
    expect(options?.method).toBe('POST')
    created = true
    return jsonResponse(transaction(27))
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Lançamento 26')
  await user.click(screen.getByRole('button', { name: 'Novo lançamento' }))
  const dialog = screen.getByRole('dialog', { name: 'Novo lançamento' })
  await user.type(within(dialog).getByRole('textbox', { name: 'Descrição' }), 'Lançamento cadastrado')
  await user.type(within(dialog).getByRole('spinbutton', { name: /Valor/ }), '10')
  await user.click(within(dialog).getByRole('button', { name: 'Salvar' }))

  expect(await screen.findByText('Lançamento 27')).toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(lastPageCall(fetchMock)).toContain('pagina=0&tamanho=25')
  expect(pageCalls(fetchMock)).toHaveLength(3)
})

it('volta de página vazia causada por alteração concorrente sem chamar o mês inteiro de vazio', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi((url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPage, 0, true) : pageResponse([], 1, false))
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(pageCalls(fetchMock)).toHaveLength(3))
  expect(await screen.findByText('Lançamento 1')).toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(screen.queryByText('Nenhum lançamento neste mês')).not.toBeInTheDocument()
})

it('não recua nem apaga a linha se a exclusão falhar', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi((url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPage, 0, true) : pageResponse([transaction(26)], 1, false),
  () => jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Exclusão indisponível' }, 503))
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Lançamento 26')
  await user.click(screen.getByRole('button', { name: 'Excluir lançamento' }))

  expect(await screen.findByText('Exclusão indisponível')).toBeInTheDocument()
  expect(screen.getByText('Lançamento 26')).toBeInTheDocument()
  expect(screen.getByText('Página 2')).toBeInTheDocument()
  expect(pageCalls(fetchMock)).toHaveLength(2)
})

it('ignora a resposta atrasada de uma página da competência anterior', async () => {
  const user = userEvent.setup()
  const current = new Date()
  const previous = new Date(current.getFullYear(), current.getMonth() - 1, 1)
  let releaseOldPage!: (response: Response) => void
  const oldPage = new Promise<Response>((resolve) => { releaseOldPage = resolve })
  const fetchMock = mockApi((url) => {
    if (Number(url.searchParams.get('mes')) === previous.getMonth() + 1
      && Number(url.searchParams.get('ano')) === previous.getFullYear()) {
      return pageResponse([transaction(90)], 0, false)
    }
    return url.searchParams.get('pagina') === '0' ? pageResponse(firstPage, 0, true) : oldPage
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(pageCalls(fetchMock)).toHaveLength(2))
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))
  expect(await screen.findByText('Lançamento 90')).toBeInTheDocument()

  await act(async () => { releaseOldPage(pageResponse([transaction(26)], 1, false)); await oldPage })
  expect(pageCalls(fetchMock)).toHaveLength(3)
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(screen.queryByText('Lançamento 26')).not.toBeInTheDocument()
})

it('mostra erro, não mês vazio, se os headers da primeira página faltarem; outras abas abrem', async () => {
  const user = userEvent.setup()
  mockApi(() => jsonResponse([]))
  renderPage()
  expect(await screen.findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(screen.queryByText('Nenhum lançamento neste mês')).not.toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  expect(screen.getByText('Transferência de teste')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Recorrências', pressed: false }))
  expect(screen.getByText('Recorrência de teste')).toBeInTheDocument()
})

const transfersFirstPage = Array.from({ length: 25 }, (_, index) => ({
  ...transfer, id: index + 1, descricao: `Transferência ${index + 1}`,
}))
const transferLast = { ...transfer, id: 26, descricao: 'Transferência 26' }

function transferCalls(fetchMock: ReturnType<typeof vi.fn<typeof fetch>>) {
  return fetchMock.mock.calls.map(([input, options]) => ({ url: String(input), method: options?.method }))
    .filter(({ url, method }) => url.includes('/api/transferencias?') && method === 'GET')
}

it('pagina transferências sem recarregar lançamentos ou recorrências e preserva ambas as páginas', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi((url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(firstPage, 0, true) : pageResponse([transaction(26)], 1, false),
  undefined, { page: (url) => url.searchParams.get('pagina') === '0'
    ? pageResponse(transfersFirstPage, 0, true) : pageResponse([transferLast], 1, false) })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Lançamento 26')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))

  expect(await screen.findByText('Transferência 1')).toBeInTheDocument()
  const nav = () => screen.getByRole('navigation', { name: 'Páginas de transferências' })
  expect(within(nav()).getByText('Página 1')).toBeInTheDocument()
  expect(within(nav()).getByRole('button', { name: 'Anterior' })).toBeDisabled()
  expect(transferCalls(fetchMock)[0].url).toContain('pagina=0&tamanho=25')
  await user.click(within(nav()).getByRole('button', { name: 'Próxima' }))
  expect(await screen.findByText('Transferência 26')).toBeInTheDocument()
  expect(screen.queryByText('Transferência 1')).not.toBeInTheDocument()
  expect(within(nav()).getByText('Página 2')).toBeInTheDocument()
  expect(within(nav()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(pageCalls(fetchMock)).toHaveLength(2)
  expect(transferCalls(fetchMock)).toHaveLength(2)

  await user.click(screen.getByRole('button', { name: 'Recorrências', pressed: false }))
  expect(screen.getByText('Recorrência de teste')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Lançamentos', pressed: false }))
  expect(await screen.findByText('Lançamento 26')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  expect(await screen.findByText('Transferência 26')).toBeInTheDocument()
  expect(within(nav()).getByText('Página 2')).toBeInTheDocument()
  expect(transferCalls(fetchMock)).toHaveLength(3)
})

it('troca de mês reinicia a página de transferências sem exibir itens antigos', async () => {
  const user = userEvent.setup()
  const current = new Date()
  const previous = new Date(current.getFullYear(), current.getMonth() - 1, 1)
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: (url) => Number(url.searchParams.get('mes')) === previous.getMonth() + 1
      && Number(url.searchParams.get('ano')) === previous.getFullYear()
      ? pageResponse([{ ...transfer, id: 90, descricao: 'Transferência do mês anterior' }], 0, false)
      : url.searchParams.get('pagina') === '0'
        ? pageResponse(transfersFirstPage, 0, true) : pageResponse([transferLast], 1, false),
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Transferência 26')
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))

  expect(await screen.findByText('Transferência do mês anterior')).toBeInTheDocument()
  expect(screen.queryByText('Transferência 26')).not.toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(transferCalls(fetchMock).slice(-1)[0].url).toContain(`ano=${previous.getFullYear()}&mes=${previous.getMonth() + 1}&pagina=0&tamanho=25`)
})

it('resposta paginada inválida não vira mês vazio; retry afeta só transferências', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: () => ++attempts === 1 ? jsonResponse([]) : pageResponse([transfer], 0, false),
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  expect(await screen.findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma transferência no mês')).not.toBeInTheDocument()
  expect(pageCalls(fetchMock)).toHaveLength(1)

  await user.click(screen.getByRole('button', { name: 'Tentar novamente' }))
  expect(await screen.findByText('Transferência de teste')).toBeInTheDocument()
  expect(transferCalls(fetchMock)).toHaveLength(2)
  expect(pageCalls(fetchMock)).toHaveLength(1)
  expect(fetchMock).toHaveBeenCalledTimes(6) // 3 fontes fixas + 1 lançamento + 2 tentativas de transferência
})

it('cancelar a única transferência da última página volta à anterior e atualiza lançamentos', async () => {
  const user = userEvent.setup()
  let canceled = false
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(transfersFirstPage, 0, !canceled)
      : pageResponse(canceled ? [] : [transferLast], 1, false),
    mutation: () => { canceled = true; return noContentResponse() },
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Transferência 26')
  await user.click(screen.getByRole('button', { name: 'Estornar transferência' }))

  expect(await screen.findByText('Transferência 1')).toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma transferência no mês')).not.toBeInTheDocument()
  expect(transferCalls(fetchMock).slice(-1)[0].url).toContain('pagina=0&tamanho=25')
  await user.click(screen.getByRole('button', { name: 'Lançamentos', pressed: false }))
  expect(await screen.findByText('Lançamento 1')).toBeInTheDocument()
  expect(pageCalls(fetchMock)).toHaveLength(2)
})

it('não recua nem apaga transferência se o cancelamento falhar', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(transfersFirstPage, 0, true) : pageResponse([transferLast], 1, false),
    mutation: () => jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Cancelamento indisponível' }, 503),
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Transferência 26')
  await user.click(screen.getByRole('button', { name: 'Estornar transferência' }))

  expect(await screen.findByText('Cancelamento indisponível')).toBeInTheDocument()
  expect(screen.getByText('Transferência 26')).toBeInTheDocument()
  expect(screen.getByText('Página 2')).toBeInTheDocument()
  expect(transferCalls(fetchMock)).toHaveLength(2)
})

it('criar transferência a partir da segunda página retorna à primeira', async () => {
  const user = userEvent.setup()
  let created = false
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    accounts: [account, { ...account, id: 2, nome: 'Destino' }],
    page: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(created ? [{ ...transfer, id: 27, descricao: 'Nova transferência' }, ...transfersFirstPage.slice(0, 24)] : transfersFirstPage, 0, true)
      : pageResponse([transferLast], 1, false),
    mutation: (_url, options) => { expect(options?.method).toBe('POST'); created = true; return jsonResponse(transfer) },
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Transferência 26')
  await user.click(screen.getByRole('button', { name: 'Transferir' }))
  const dialog = screen.getByRole('dialog', { name: 'Transferir entre contas' })
  await user.type(within(dialog).getByRole('textbox', { name: 'Descrição' }), 'Nova transferência')
  await user.type(within(dialog).getByRole('spinbutton', { name: /Valor/ }), '5')
  await user.click(within(dialog).getByRole('button', { name: 'Confirmar transferência' }))

  expect(await screen.findByText('Nova transferência')).toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(transferCalls(fetchMock).slice(-1)[0].url).toContain('pagina=0&tamanho=25')
  expect(transferCalls(fetchMock)).toHaveLength(3)
})

it('página final vazia após concorrência recua sem declarar o mês vazio', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: (url) => url.searchParams.get('pagina') === '0'
      ? pageResponse(transfersFirstPage, 0, true) : pageResponse([], 1, false),
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(transferCalls(fetchMock)).toHaveLength(3))
  expect(await screen.findByText('Transferência 1')).toBeInTheDocument()
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma transferência no mês')).not.toBeInTheDocument()
})

it('distingue mês realmente vazio de uma falha de paginação após cancelar', async () => {
  const user = userEvent.setup()
  let canceled = false
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: () => pageResponse(canceled ? [] : [transfer], 0, false),
    mutation: () => { canceled = true; return noContentResponse() },
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência de teste')
  await user.click(screen.getByRole('button', { name: 'Estornar transferência' }))

  expect(await screen.findByText('Nenhuma transferência no mês')).toBeInTheDocument()
  const nav = screen.getByRole('navigation', { name: 'Páginas de transferências' })
  expect(within(nav).getByText('Página 1')).toBeInTheDocument()
  expect(within(nav).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(transferCalls(fetchMock)).toHaveLength(2)
})

it('resposta atrasada da transferência de outro mês não sobrescreve a competência atual', async () => {
  const user = userEvent.setup()
  const current = new Date()
  const previous = new Date(current.getFullYear(), current.getMonth() - 1, 1)
  let releaseOldPage!: (response: Response) => void
  const oldPage = new Promise<Response>((resolve) => { releaseOldPage = resolve })
  const fetchMock = mockApi(() => pageResponse([transaction(1)], 0, false), undefined, {
    page: (url) => {
      if (Number(url.searchParams.get('mes')) === previous.getMonth() + 1
        && Number(url.searchParams.get('ano')) === previous.getFullYear()) {
        return pageResponse([{ ...transfer, id: 90, descricao: 'Transferência anterior' }], 0, false)
      }
      return url.searchParams.get('pagina') === '0'
        ? pageResponse(transfersFirstPage, 0, true) : oldPage
    },
  })
  renderPage()
  await screen.findByText('Lançamento 1')
  await user.click(screen.getByRole('button', { name: 'Transferências', pressed: false }))
  await screen.findByText('Transferência 1')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await waitFor(() => expect(transferCalls(fetchMock)).toHaveLength(2))
  await user.click(screen.getByRole('button', { name: 'Mês anterior' }))
  expect(await screen.findByText('Transferência anterior')).toBeInTheDocument()

  await act(async () => { releaseOldPage(pageResponse([transferLast], 1, false)); await oldPage })
  expect(transferCalls(fetchMock)).toHaveLength(3)
  expect(screen.getByText('Página 1')).toBeInTheDocument()
  expect(screen.queryByText('Transferência 26')).not.toBeInTheDocument()
})
