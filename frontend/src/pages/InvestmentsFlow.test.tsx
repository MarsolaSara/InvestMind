import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import App from '../App'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'

const account = {
  id: 5,
  nome: 'Conta principal',
  tipo: 'CORRENTE',
  instituicao: 'Banco teste',
  saldoInicial: 5000,
  dataSaldoInicial: '2026-01-01',
  saldoAtual: 5000,
  incluirPatrimonio: true,
  ativa: true,
  dataCriacao: '2026-01-01T10:00:00',
}

function emptyPortfolio(url: string, method: string) {
  if (url.includes('/api/notificacoes/nao-lidas/count')) return jsonResponse(0)
  if (url.includes('/api/carteira/resumo')) return jsonResponse({
    patrimonioTotal: 5000,
    saldoContas: 5000,
    valorAtualInvestimentos: 0,
    faturasEmAberto: 0,
    valorInvestido: 0,
    lucroPrejuizo: 0,
    rentabilidadePercentual: 0,
    rentabilidadeCalculavel: false,
    quantidadeAtivos: 0,
    lucroRealizado: 0,
    lucroNaoRealizado: 0,
  })
  if (url.includes('/api/carteira/distribuicao') || url.includes('/api/carteira/evolucao')) return jsonResponse([])
  if (url.endsWith('/api/investimentos') && method === 'GET') return jsonResponse([])
  if (url.endsWith('/api/contas')) return jsonResponse([account])
  if (url.includes('/api/mercado/ativos?')) return jsonResponse({
    resultados: [{
      ticker: 'VALE3',
      nome: 'Vale',
      tipoAtivo: 'ACAO',
      preco: 62,
      variacaoPercentual: 1.25,
      moeda: 'BRL',
      setor: 'Materiais básicos',
      volume: 1000,
    }],
    atualizadoEm: '2026-11-08T12:00:00Z',
  })
  return null
}

describe('fluxo guiado de investimentos', () => {
  it('busca um ativo real, revisa o registro e envia chave idempotente', async () => {
    const user = userEvent.setup()
    let idempotencyKey: string | null = null
    const fetchMock = vi.fn<typeof fetch>((input, init) => {
      const url = String(input)
      const method = init?.method ?? 'GET'
      const common = emptyPortfolio(url, method)
      if (common) return Promise.resolve(common)

      if (url.endsWith('/api/mercado/ativos/VALE3')) return Promise.resolve(jsonResponse({
        ticker: 'VALE3',
        nome: 'Vale ON',
        nomeLongo: 'Vale S.A.',
        tipoAtivo: 'ACAO',
        moeda: 'BRL',
        preco: 62,
        variacao: 0.76,
        variacaoPercentual: 1.25,
        abertura: 61.2,
        fechamentoAnterior: 61.24,
        maximaDia: 62.5,
        minimaDia: 60.9,
        maxima52Semanas: 70,
        minima52Semanas: 48,
        valorMercado: 280000000000,
        volume: 1000,
        atualizadoEm: '2026-11-08T12:00:00Z',
        cotacaoDetalhadaDisponivel: false,
        investimentoId: null,
        quantidadeCarteira: 0,
      }))
      if (url.includes('/api/mercado/ativos/VALE3/historico')) return Promise.resolve(jsonResponse({
        mensagem: 'Histórico de mercado temporariamente indisponível',
      }, 502))
      if (url.endsWith('/api/investimentos') && method === 'POST') {
        idempotencyKey = new Headers(init?.headers).get('Idempotency-Key')
        return Promise.resolve(jsonResponse({
          id: 91,
          ticker: 'VALE3',
          nome: 'Vale ON',
          tipoAtivo: 'ACAO',
          quantidade: 2,
          precoMedio: 60,
          precoAtual: 62,
          cotacaoAtualDisponivel: false,
          valorInvestido: 120,
          valorAtual: 124,
          lucroPrejuizo: 4,
          rentabilidadePercentual: 3.33,
          dataCompra: '2026-11-08',
        }, 201))
      }
      if (url.endsWith('/api/investimentos/91/movimentacoes')) return Promise.resolve(jsonResponse([{
        id: 501,
        tipo: 'COMPRA',
        quantidade: 2,
        precoUnitario: 60,
        valorTotal: 120,
        lucroRealizado: 0,
        dataMovimentacao: '2026-11-08T10:30:00',
        contaId: 5,
        contaNome: 'Conta principal',
      }]))

      throw new Error(`Requisição não simulada: ${method} ${url}`)
    })
    vi.stubGlobal('fetch', fetchMock)
    storeToken(createTestToken())
    window.history.replaceState(null, '', '/app/investimentos')
    render(<App />)

    expect(await screen.findByRole('heading', { name: 'Evolução patrimonial' })).toBeInTheDocument()
    const marketAssets = await screen.findAllByRole(
      'button',
      { name: /VALE3/i },
      { timeout: 10_000 },
    )
    await user.click(marketAssets[0])
    expect(await screen.findByRole('heading', { name: 'VALE3' })).toBeInTheDocument()
    expect(screen.getByText(/fonte disponibilizou apenas a cotação resumida/i)).toBeInTheDocument()
    expect(await screen.findByText(/gráfico mostra somente a cotação atual disponível/i)).toBeInTheDocument()
    expect(screen.getByText(/Preço disponível/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Registrar compra' }))
    expect(screen.getByLabelText(/Preço unitário informado/)).toHaveValue(null)
    expect(screen.getByText('Valor total estimado').parentElement).toHaveTextContent('—')
    await user.type(screen.getByLabelText('Quantidade'), '2')
    const priceInput = screen.getByLabelText(/Preço unitário informado/)
    await user.type(priceInput, '60')
    await user.click(screen.getByRole('button', { name: 'Revisar operação' }))
    expect(screen.getByText('Revise antes de confirmar')).toBeInTheDocument()

    await user.click(screen.getByRole('checkbox'))
    await user.click(screen.getByRole('button', { name: 'Confirmar registro' }))

    expect(await screen.findByRole('heading', { name: 'Registro concluído' })).toBeInTheDocument()
    expect(screen.getByText('POS-91')).toBeInTheDocument()
    expect(idempotencyKey).toMatch(/^[A-Za-z0-9._:-]{8,64}$/)
  }, 10_000)
})
