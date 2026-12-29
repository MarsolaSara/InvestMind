import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import App from '../App'
import { storeToken } from '../auth/session'
import { createTestToken, jsonResponse } from '../test/helpers'

function status(consentimentoAtivo: boolean) {
  return {
    consentimentoAtivo,
    requerNovoConsentimento: false,
    versaoTermos: '1.0',
    consentidoEm: consentimentoAtivo ? '2026-11-08T10:00:00' : null,
    revogadoEm: null,
    modo: 'LOCAL',
    respostasGenerativasDisponiveis: false,
    perguntasLocaisDisponiveis: true,
    provedor: 'DESABILITADO',
    limitePerguntas: 10,
    janelaLimiteSegundos: 3600,
    conversasPersistidas: false,
    dadosAnalisados: [
      'Totais mensais de receitas, despesas, aportes e resgates',
      'Totais de patrimônio, contas, investimentos e faturas',
    ],
  }
}

const summary = {
  geradoEm: '2026-11-08T10:00:00',
  indicadores: {
    competencia: '2026-11',
    receitas: 5000,
    despesas: 3000,
    saldoLivre: 2000,
    variacaoDespesasPercentual: -10,
    patrimonioTotal: 12000,
    faturasEmAberto: 500,
    quantidadeAtivos: 2,
    metasAtivas: 1,
    orcamentosEmAlerta: 0,
    orcamentosExcedidos: 0,
  },
  insights: [{
    codigo: 'FLUXO_MENSAL',
    titulo: 'Saldo livre mensal positivo',
    descricao: 'As entradas líquidas ficaram acima das saídas.',
    tom: 'POSITIVO',
  }],
  aviso: 'Conteúdo educativo. Não é recomendação de investimento.',
}

function openAssistant() {
  storeToken(createTestToken())
  window.history.replaceState(null, '', '/app/assistente')
}

describe('InvestMind AI', () => {
  it('exige consentimento explícito antes de gerar insights', async () => {
    const user = userEvent.setup()
    let consented = false
    const fetchMock = vi.fn<typeof fetch>((input, init) => {
      const url = String(input)
      if (url.includes('/api/notificacoes/nao-lidas/count')) {
        return Promise.resolve(jsonResponse(0))
      }
      if (url.endsWith('/api/assistente/status')) {
        return Promise.resolve(jsonResponse(status(consented)))
      }
      if (url.endsWith('/api/assistente/consentimento') && init?.method === 'PUT') {
        consented = true
        return Promise.resolve(jsonResponse(status(true)))
      }
      if (url.endsWith('/api/assistente/insights')) {
        return Promise.resolve(jsonResponse(summary))
      }
      throw new Error(`Requisição não simulada: ${url}`)
    })
    vi.stubGlobal('fetch', fetchMock)
    openAssistant()
    render(<App />)

    expect(await screen.findByRole('heading', {
      name: 'Insights financeiros sob seu controle.',
    })).toBeInTheDocument()

    const acceptButton = screen.getByRole('button', {
      name: 'Aceitar e gerar insights',
    })
    expect(acceptButton).toBeDisabled()

    await user.click(screen.getByRole('checkbox'))
    expect(acceptButton).toBeEnabled()
    await user.click(acceptButton)

    expect(await screen.findByText('Saldo livre mensal positivo')).toBeInTheDocument()
    expect(screen.getByText('Modo local ativo')).toBeInTheDocument()

    const consentCall = fetchMock.mock.calls.find(([input, init]) =>
      String(input).endsWith('/api/assistente/consentimento')
        && init?.method === 'PUT',
    )
    expect(consentCall).toBeDefined()
    expect(JSON.parse(String(consentCall?.[1]?.body))).toEqual({
      aceito: true,
      versaoTermos: '1.0',
    })
  })

  it('responde perguntas locais sem provedor externo', async () => {
    const user = userEvent.setup()
    const fetchMock = vi.fn<typeof fetch>((input, init) => {
      const url = String(input)
      if (url.includes('/api/notificacoes/nao-lidas/count')) {
        return Promise.resolve(jsonResponse(0))
      }
      if (url.endsWith('/api/assistente/status')) {
        return Promise.resolve(jsonResponse(status(true)))
      }
      if (url.endsWith('/api/assistente/insights')) {
        return Promise.resolve(jsonResponse(summary))
      }
      if (url.endsWith('/api/assistente/perguntas') && init?.method === 'POST') {
        return Promise.resolve(jsonResponse({
          resposta: 'Em novembro de 2026, suas despesas registradas somam R$ 3.000,00.',
          provedor: 'LOCAL',
          geradoEm: '2026-11-08T10:01:00',
          persistida: false,
          aviso: 'Conteúdo educativo. Não é recomendação de investimento.',
        }))
      }
      throw new Error(`Requisição não simulada: ${url}`)
    })
    vi.stubGlobal('fetch', fetchMock)
    openAssistant()
    render(<App />)

    expect(await screen.findByText('Perguntas locais ativas')).toBeInTheDocument()
    const question = screen.getByLabelText('Sua pergunta')
    expect(question).toBeEnabled()
    await user.type(question, 'Quanto gastei neste mês?')
    await user.click(screen.getByRole('button', { name: 'Enviar pergunta' }))

    expect(await screen.findByText(/suas despesas registradas somam R\$ 3\.000,00/)).toBeInTheDocument()
    await waitFor(() => expect(fetchMock.mock.calls.some(([input, init]) =>
      String(input).endsWith('/api/assistente/perguntas')
        && init?.method === 'POST',
    )).toBe(true))
  })
})
