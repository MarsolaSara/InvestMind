import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import type { Notificacao } from '../api/finance'
import { AuthProvider } from '../auth/AuthProvider'
import { storeToken } from '../auth/session'
import { AppLayout } from '../components/AppLayout'
import { createTestToken, jsonResponse } from '../test/helpers'
import { ThemeProvider } from '../theme/ThemeProvider'
import { NotificationsPage } from './NotificationsPage'

// Registros sintéticos restritos aos mocks destes testes.
function notice(id: number, lida = false): Notificacao {
  return { id, titulo: `Aviso ${id}`, mensagem: `Mensagem ${id}`,
    tipo: 'ALERTA', lida, dataCriacao: '2026-12-08T10:00:00' }
}

const firstPage = Array.from({ length: 25 }, (_, index) => notice(25 - index))

function page(items: Notificacao[], number: number, hasNext: boolean) {
  return new Response(JSON.stringify(items), { headers: {
    'Content-Type': 'application/json', 'X-Page-Number': String(number),
    'X-Page-Size': '25', 'X-Has-Next': String(hasNext),
  } })
}

type Respond = (url: URL) => Response | Promise<Response>
type FetchMock = ReturnType<typeof vi.fn<typeof fetch>>

function mockApi(handlers: {
  all?: Respond
  unread?: Respond
  count?: Respond
  bulk?: Respond
  read?: Respond
  remove?: Respond
}) {
  const fetchMock = vi.fn<typeof fetch>((input, options) => {
    const url = new URL(String(input), 'http://localhost')
    const method = options?.method ?? 'GET'
    if (url.pathname === '/api/notificacoes/nao-lidas/count') {
      return Promise.resolve(handlers.count?.(url) ?? jsonResponse(26))
    }
    if (url.pathname === '/api/notificacoes/nao-lidas/lida' && method === 'PATCH') {
      return Promise.resolve(handlers.bulk?.(url) ?? new Response(null, { status: 204 }))
    }
    if (url.pathname === '/api/notificacoes/nao-lidas') {
      return Promise.resolve(handlers.unread?.(url) ?? (url.searchParams.get('pagina') === '0'
        ? page(firstPage, 0, true) : page([notice(26)], 1, false)))
    }
    if (url.pathname.startsWith('/api/notificacoes/') && method === 'PATCH') {
      return Promise.resolve(handlers.read?.(url) ?? jsonResponse(notice(26, true)))
    }
    if (url.pathname.startsWith('/api/notificacoes/') && method === 'DELETE') {
      return Promise.resolve(handlers.remove?.(url) ?? new Response(null, { status: 204 }))
    }
    if (url.pathname === '/api/notificacoes') {
      return Promise.resolve(handlers.all?.(url) ?? (url.searchParams.get('pagina') === '0'
        ? page(firstPage, 0, true) : page([notice(26)], 1, false)))
    }
    throw new Error(`Rota inesperada: ${method} ${url.pathname}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage() {
  storeToken(createTestToken())
  render(<MemoryRouter><AuthProvider><NotificationsPage /></AuthProvider></MemoryRouter>)
}

function calls(fetchMock: FetchMock, path: string, method = 'GET') {
  return fetchMock.mock.calls.filter(([input, options]) => {
    const url = new URL(String(input), 'http://localhost')
    return url.pathname === path && (options?.method ?? 'GET') === method
  })
}

it('pagina todas as notificações sem inventar total e conserva contagem global de não lidas', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({})
  renderPage()
  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  await waitFor(() => expect(screen.getByRole('button', { name: /Não lidas/ })).toHaveTextContent('26'))
  expect(screen.getByRole('button', { name: /^Todas/ })).not.toHaveTextContent('26')
  const nav = () => screen.getByRole('navigation', { name: 'Páginas de notificações' })
  await user.click(within(nav()).getByRole('button', { name: 'Próxima' }))

  expect(await screen.findByText('Aviso 26')).toBeInTheDocument()
  expect(screen.queryByText('Aviso 25')).not.toBeInTheDocument()
  expect(within(nav()).getByText('Página 2')).toBeInTheDocument()
  expect(within(nav()).getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(2)
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/count')).toHaveLength(1)
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas')).toHaveLength(0)
  expect(String(calls(fetchMock, '/api/notificacoes')[0][0])).toContain('pagina=0&tamanho=25')
  const headers = calls(fetchMock, '/api/notificacoes')[0][1]?.headers as Headers
  expect(headers.get('Authorization')).toMatch(/^Bearer /)
})

it('mantém páginas independentes por filtro e usa o endpoint de não lidas', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({})
  renderPage()
  await screen.findByText('Aviso 25')
  await user.click(within(screen.getByRole('navigation', { name: 'Páginas de notificações' })).getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Aviso 26')
  await user.click(screen.getByRole('button', { name: /Não lidas/ }))
  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  const nav = () => screen.getByRole('navigation', { name: 'Páginas de notificações não lidas' })
  await user.click(within(nav()).getByRole('button', { name: 'Próxima' }))
  expect(await screen.findByText('Aviso 26')).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: /^Todas/ }))
  expect(await screen.findByText('Aviso 26')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de notificações' })).toHaveTextContent('Página 2')
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas')).toHaveLength(2)
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(3)
})

it('marca todas de uma vez, inclusive fora da página visível, e atualiza filtro e contagem', async () => {
  const user = userEvent.setup()
  let marked = false
  const fetchMock = mockApi({
    count: () => jsonResponse(marked ? 0 : 26),
    all: (url) => url.searchParams.get('pagina') === '0'
      ? page(marked ? firstPage.map((item) => ({ ...item, lida: true })) : firstPage, 0, true)
      : page([notice(26, marked)], 1, false),
    unread: (url) => marked ? page([], 0, false) : url.searchParams.get('pagina') === '0'
      ? page(firstPage, 0, true) : page([notice(26)], 1, false),
    bulk: () => { marked = true; return new Response(null, { status: 204 }) },
  })
  renderPage()
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: /Não lidas/ }))
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  await screen.findByText('Aviso 26')
  await user.click(screen.getByRole('button', { name: 'Marcar todas como lidas' }))

  expect(await screen.findByText('Tudo em dia por aqui')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de notificações não lidas' })).toHaveTextContent('Página 1')
  await waitFor(() => expect(screen.getByRole('button', { name: /Não lidas/ })).toHaveTextContent('0'))
  expect(screen.queryByRole('button', { name: 'Marcar todas como lidas' })).not.toBeInTheDocument()
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/lida', 'PATCH')).toHaveLength(1)
  expect(calls(fetchMock, '/api/notificacoes/26/lida', 'PATCH')).toHaveLength(0)
  await user.click(screen.getByRole('button', { name: /^Todas/ }))
  await screen.findByText('Aviso 25')
  expect(screen.queryByRole('button', { name: 'Marcar como lida' })).not.toBeInTheDocument()
})

it('falha ao marcar todas preserva contagem e registros, sem tentativa por item', async () => {
  const user = userEvent.setup()
  const fetchMock = mockApi({ bulk: () => jsonResponse({
    status: 503, erro: 'Falha', mensagem: 'Não foi possível marcar todas',
  }, 503) })
  renderPage()
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: 'Marcar todas como lidas' }))

  expect(await screen.findByText('Não foi possível marcar todas')).toBeInTheDocument()
  expect(screen.getByText('Aviso 25')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /Não lidas/ })).toHaveTextContent('26')
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(1)
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/count')).toHaveLength(1)
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/lida', 'PATCH')).toHaveLength(1)
})

it('lê a última não lida de uma página posterior e recua sem tratar erro como vazio', async () => {
  const user = userEvent.setup()
  let read = false
  const fetchMock = mockApi({
    count: () => jsonResponse(read ? 25 : 26),
    unread: (url) => url.searchParams.get('pagina') === '0'
      ? page(firstPage, 0, !read) : page(read ? [] : [notice(26)], 1, false),
    read: (url) => { expect(url.pathname).toBe('/api/notificacoes/26/lida'); read = true; return jsonResponse(notice(26, true)) },
  })
  renderPage()
  await user.click(screen.getByRole('button', { name: /Não lidas/ }))
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  const row = (await screen.findByText('Aviso 26')).closest('article')!
  await user.click(within(row).getByRole('button', { name: 'Marcar como lida' }))

  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de notificações não lidas' })).toHaveTextContent('Página 1')
  await waitFor(() => expect(screen.getByRole('button', { name: /Não lidas/ })).toHaveTextContent('25'))
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas')).toHaveLength(4)
})

it('excluir única notificação da página final recua; falha na exclusão mantém a linha', async () => {
  const user = userEvent.setup()
  let attempts = 0
  let deleted = false
  const fetchMock = mockApi({
    all: (url) => url.searchParams.get('pagina') === '0'
      ? page(firstPage, 0, !deleted) : page(deleted ? [] : [notice(26)], 1, false),
    remove: () => ++attempts === 1
      ? jsonResponse({ status: 409, erro: 'Falha', mensagem: 'Exclusão indisponível' }, 409)
      : (deleted = true, new Response(null, { status: 204 })),
  })
  renderPage()
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  const row = (await screen.findByText('Aviso 26')).closest('article')!
  await user.click(within(row).getByRole('button', { name: 'Excluir notificação' }))
  expect(await screen.findByText('Exclusão indisponível')).toBeInTheDocument()
  expect(screen.getByText('Aviso 26')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(2)
  await user.click(within(row).getByRole('button', { name: 'Excluir notificação' }))

  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de notificações' })).toHaveTextContent('Página 1')
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(4)
})

it('headers ausentes causam erro recuperável da lista sem apagar contagem global', async () => {
  const user = userEvent.setup()
  let attempts = 0
  const fetchMock = mockApi({ all: () => ++attempts === 1
    ? jsonResponse([]) : page(firstPage, 0, true) })
  renderPage()
  expect(await screen.findByText('A API não confirmou a paginação da lista. Tente novamente.')).toBeInTheDocument()
  expect(screen.queryByText('Nenhuma notificação')).not.toBeInTheDocument()
  await waitFor(() => expect(screen.getByRole('button', { name: /Não lidas/ })).toHaveTextContent('26'))
  await user.click(screen.getByRole('button', { name: 'Tentar novamente' }))
  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(2)
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/count')).toHaveLength(1)
})

it('falha da contagem não vira zero e não impede lista nem operação em lote', async () => {
  const user = userEvent.setup()
  let countAttempts = 0
  const fetchMock = mockApi({ count: () => ++countAttempts === 1
    ? jsonResponse({ status: 503, erro: 'Falha', mensagem: 'Contagem indisponível' }, 503)
    : jsonResponse(26) })
  renderPage()
  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  const unavailable = await screen.findByText('Indisponível')
  const toolbar = unavailable.closest<HTMLElement>('.toolbar-summary')!
  expect(screen.getByRole('button', { name: /Não lidas/ })).not.toHaveTextContent('0')
  expect(screen.getByRole('button', { name: 'Marcar todas como lidas' })).toBeInTheDocument()
  await user.click(within(toolbar).getByRole('button', { name: 'Tentar novamente' }))

  expect(await within(toolbar).findByText('26')).toBeInTheDocument()
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(1)
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/count')).toHaveLength(2)
})

it('página inicial validamente vazia confirma ausência; página posterior vazia recua', async () => {
  const user = userEvent.setup()
  let any = true
  const fetchMock = mockApi({ all: (url) => url.searchParams.get('pagina') === '0'
    ? page(any ? firstPage : [], 0, any) : page([], 1, false) })
  renderPage()
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: 'Próxima' }))
  expect(await screen.findByText('Aviso 25')).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Páginas de notificações' })).toHaveTextContent('Página 1')
  any = false
  await user.click(screen.getByRole('button', { name: /Não lidas/ }))
  await user.click(screen.getByRole('button', { name: /^Todas/ }))
  expect(await screen.findByText('Nenhuma notificação')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Próxima' })).toBeDisabled()
  expect(calls(fetchMock, '/api/notificacoes')).toHaveLength(4)
})

it('resposta atrasada de outro filtro não substitui notificações atuais', async () => {
  const user = userEvent.setup()
  let release!: (response: Response) => void
  const stale = new Promise<Response>((resolve) => { release = resolve })
  let unreadRequests = 0
  const fetchMock = mockApi({ unread: () => ++unreadRequests === 1
    ? stale : page([notice(90)], 0, false) })
  renderPage()
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: /Não lidas/ }))
  await waitFor(() => expect(calls(fetchMock, '/api/notificacoes/nao-lidas')).toHaveLength(1))
  await user.click(screen.getByRole('button', { name: /^Todas/ }))
  await screen.findByText('Aviso 25')
  await user.click(screen.getByRole('button', { name: /Não lidas/ }))
  expect(await screen.findByText('Aviso 90')).toBeInTheDocument()

  await act(async () => { release(page([notice(99)], 0, false)); await stale })
  expect(screen.getByText('Aviso 90')).toBeInTheDocument()
  expect(screen.queryByText('Aviso 99')).not.toBeInTheDocument()
})

it('atualiza o indicador do cabeçalho após marcar todas na rota protegida', async () => {
  const user = userEvent.setup()
  let marked = false
  const fetchMock = mockApi({
    count: () => jsonResponse(marked ? 0 : 26),
    bulk: () => { marked = true; return new Response(null, { status: 204 }) },
  })
  storeToken(createTestToken())
  render(<ThemeProvider><AuthProvider><MemoryRouter initialEntries={['/app/notificacoes']}>
    <Routes><Route path="/app" element={<AppLayout />}>
      <Route path="notificacoes" element={<NotificationsPage />} />
    </Route></Routes>
  </MemoryRouter></AuthProvider></ThemeProvider>)

  await screen.findByText('Aviso 25')
  expect(await screen.findByRole('link', { name: '26 notificações não lidas' })).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Marcar todas como lidas' }))
  expect(await screen.findByRole('link', { name: '0 notificações não lidas' })).toBeInTheDocument()
  expect(calls(fetchMock, '/api/notificacoes/nao-lidas/count').length).toBeGreaterThanOrEqual(3)
})
