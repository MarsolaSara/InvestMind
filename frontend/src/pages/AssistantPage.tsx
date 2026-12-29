import { useCallback, useState, type FormEvent } from 'react'
import { ApiError } from '../api/http'
import {
  financeApi,
  type AssistenteInsight,
  type AssistenteResposta,
} from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon, type IconName } from '../components/Icon'
import {
  Badge,
  ErrorState,
  FormError,
  LoadingState,
  Modal,
  PageHeader,
  PrimaryButton,
  SecondaryButton,
} from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, monthName, percent } from '../utils/format'

const insightIcons: Record<AssistenteInsight['tom'], IconName> = {
  POSITIVO: 'check',
  ATENCAO: 'warning',
  INFORMATIVO: 'sparkles',
}

function competenceLabel(value: string) {
  const [year, month] = value.split('-').map(Number)
  if (!year || !month) return value
  return monthName(year, month)
}

export function AssistantPage() {
  const { session } = useAuth()
  const [consentChecked, setConsentChecked] = useState(false)
  const [submittingConsent, setSubmittingConsent] = useState(false)
  const [showRevoke, setShowRevoke] = useState(false)
  const [question, setQuestion] = useState('')
  const [answer, setAnswer] = useState<AssistenteResposta | null>(null)
  const [submittingQuestion, setSubmittingQuestion] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  useDocumentTitle('InvestMind AI')

  const loader = useCallback(async () => {
    if (!session) throw new Error('Sessão indisponível')
    const status = await financeApi.assistenteStatus(session.token)
    if (!status.consentimentoAtivo) {
      return { status, summary: null, summaryError: null }
    }

    try {
      const summary = await financeApi.assistenteInsights(session.token)
      return { status, summary, summaryError: null }
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) throw error
      return { status, summary: null, summaryError: readableError(error) }
    }
  }, [session])

  const { data, loading, error, refresh } = useApiResource(loader)
  const questionsAvailable = data?.status.perguntasLocaisDisponiveis === true
    || data?.status.respostasGenerativasDisponiveis === true

  async function acceptConsent() {
    if (!session || !data || !consentChecked) return
    setSubmittingConsent(true)
    setActionError(null)
    try {
      await financeApi.aceitarConsentimentoAssistente(
        session.token,
        data.status.versaoTermos,
      )
      setConsentChecked(false)
      refresh()
    } catch (reason) {
      setActionError(readableError(reason))
    } finally {
      setSubmittingConsent(false)
    }
  }

  async function revokeConsent() {
    if (!session) return
    setSubmittingConsent(true)
    setActionError(null)
    try {
      await financeApi.revogarConsentimentoAssistente(session.token)
      setShowRevoke(false)
      setAnswer(null)
      setQuestion('')
      refresh()
    } catch (reason) {
      setActionError(readableError(reason))
    } finally {
      setSubmittingConsent(false)
    }
  }

  async function ask(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!session || !questionsAvailable) return
    setSubmittingQuestion(true)
    setActionError(null)
    try {
      const response = await financeApi.perguntarAssistente(
        session.token,
        question.trim(),
      )
      setAnswer(response)
      setQuestion('')
    } catch (reason) {
      setActionError(readableError(reason))
    } finally {
      setSubmittingQuestion(false)
    }
  }

  if (loading && !data) {
    return <LoadingState label="Preparando o InvestMind AI…" />
  }
  if (error && !data) return <ErrorState message={error} onRetry={refresh} />
  if (!data) return null

  const { status, summary, summaryError } = data

  if (!status.consentimentoAtivo) {
    return (
      <div className="page-stack assistant-page">
        <PageHeader
          eyebrow="Privacidade primeiro"
          title="Insights financeiros sob seu controle."
          description="O InvestMind analisa somente resumos da sua própria conta após um consentimento explícito e revogável."
        />
        <div className="soft-warning" role="status">Em andamento para produção: o modo local está disponível; respostas generativas ainda não estão habilitadas.</div>

        {status.requerNovoConsentimento && (
          <div className="soft-warning">
            <Icon name="warning" size={16} />
            Os termos mudaram. Revise a versão atual antes de continuar.
          </div>
        )}

        <section className="assistant-consent panel" aria-labelledby="assistant-consent-title">
          <div className="assistant-consent-intro">
            <span className="assistant-orb"><Icon name="sparkles" size={26} /></span>
            <div>
              <Badge tone="info">Modo local e seguro</Badge>
              <h2 id="assistant-consent-title">Ative análises com privacidade</h2>
              <p>
                Os insights iniciais são calculados no backend do InvestMind,
                sem conversa armazenada e sem acesso direto de qualquer provedor ao Oracle.
              </p>
            </div>
          </div>

          <div className="assistant-trust-grid">
            <article><Icon name="shield" /><strong>Isolado por usuário</strong><span>O JWT define a única conta analisada.</span></article>
            <article><Icon name="eye" /><strong>Dados minimizados</strong><span>Descrições, e-mail, IDs e credenciais não entram no contexto.</span></article>
            <article><Icon name="trash" /><strong>Sem histórico de conversa</strong><span>Perguntas e respostas não são persistidas.</span></article>
          </div>

          <div className="assistant-data-box">
            <h3>Dados agregados analisados</h3>
            <ul>
              {status.dadosAnalisados.map((item) => (
                <li key={item}><Icon name="check" size={15} />{item}</li>
              ))}
            </ul>
          </div>

          <label className="assistant-consent-check">
            <input
              type="checkbox"
              checked={consentChecked}
              onChange={(event) => setConsentChecked(event.target.checked)}
            />
            <span>
              <strong>Concordo com a análise dos dados agregados acima.</strong>
              <small>
                Entendo que o conteúdo é educativo, não executa operações e que
                posso revogar este consentimento a qualquer momento. Termos {status.versaoTermos}.
              </small>
            </span>
          </label>
          <FormError message={actionError} />
          <div className="assistant-consent-actions">
            <PrimaryButton
              icon="sparkles"
              disabled={!consentChecked || submittingConsent}
              onClick={acceptConsent}
            >
              {submittingConsent ? 'Ativando…' : 'Aceitar e gerar insights'}
            </PrimaryButton>
          </div>
        </section>
      </div>
    )
  }

  return (
    <div className="page-stack assistant-page">
      <PageHeader
        eyebrow="Leitura educativa"
        title="Seu panorama, explicado com clareza."
        description="Diagnósticos baseados apenas nos registros agregados do InvestMind — sem ordens, promessas ou recomendações de compra."
        action={(
          <SecondaryButton icon="shield" onClick={() => setShowRevoke(true)}>
            Gerenciar consentimento
          </SecondaryButton>
        )}
      />
      <div className="soft-warning" role="status">Em andamento para produção: o modo local está disponível; respostas generativas ainda não estão habilitadas.</div>

      {error && (
        <div className="soft-warning"><Icon name="warning" size={16} />Alguns dados podem estar desatualizados. <button type="button" onClick={refresh}>Atualizar</button></div>
      )}
      <FormError message={actionError} />

      <section className="assistant-mode-banner">
        <span><Icon name={status.modo === 'LOCAL' ? 'shield' : 'sparkles'} size={20} /></span>
        <div>
          <strong>{status.modo === 'LOCAL' ? 'Modo local ativo' : 'Modo generativo ativo'}</strong>
          <p>
            {status.modo === 'LOCAL'
              ? 'Os diagnósticos e as perguntas usam regras determinísticas em Java. Nenhum dado é enviado a um modelo externo.'
              : `Respostas opcionais pelo provedor ${status.provedor}, sempre com contexto minimizado.`}
          </p>
        </div>
        <Badge tone={status.modo === 'LOCAL' ? 'success' : 'info'}>
          {status.modo === 'LOCAL' ? 'Custo zero' : status.provedor}
        </Badge>
      </section>

      {summaryError && !summary && (
        <ErrorState message={summaryError} onRetry={refresh} />
      )}

      {summary && (
        <>
          <section className="assistant-metric-grid" aria-label="Indicadores analisados">
            <article><span>Saldo livre</span><strong className={summary.indicadores.saldoLivre < 0 ? 'negative' : 'positive'}>{currency(summary.indicadores.saldoLivre)}</strong><small>{competenceLabel(summary.indicadores.competencia)}</small></article>
            <article><span>Despesas</span><strong>{currency(summary.indicadores.despesas)}</strong><small>{summary.indicadores.variacaoDespesasPercentual === null ? 'Sem base no mês anterior' : `${percent(summary.indicadores.variacaoDespesasPercentual)} vs. mês anterior`}</small></article>
            <article><span>Patrimônio registrado</span><strong>{currency(summary.indicadores.patrimonioTotal)}</strong><small>{summary.indicadores.quantidadeAtivos} ativo(s) com saldo</small></article>
            <article><span>Alertas de orçamento</span><strong>{summary.indicadores.orcamentosEmAlerta + summary.indicadores.orcamentosExcedidos}</strong><small>{summary.indicadores.orcamentosExcedidos} excedido(s)</small></article>
          </section>

          <section className="assistant-insights-section">
            <header className="panel-header">
              <div><span className="panel-kicker">Insights locais</span><h2>O que seus registros mostram</h2></div>
              <span className="assistant-updated"><Icon name="shield" size={14} /> Sem dados identificáveis</span>
            </header>
            <div className="assistant-insight-grid">
              {summary.insights.map((insight) => (
                <article className={`assistant-insight assistant-insight--${insight.tom.toLowerCase()}`} key={insight.codigo}>
                  <span><Icon name={insightIcons[insight.tom]} size={19} /></span>
                  <div><strong>{insight.titulo}</strong><p>{insight.descricao}</p></div>
                </article>
              ))}
            </div>
            <p className="assistant-disclaimer"><Icon name="warning" size={14} />{summary.aviso}</p>
          </section>
        </>
      )}

      <section className="assistant-chat panel" aria-labelledby="assistant-chat-title">
        <header>
          <span><Icon name="sparkles" size={22} /></span>
          <div><h2 id="assistant-chat-title">Pergunte ao InvestMind AI</h2><p>Uma resposta por vez, sem histórico persistido.</p></div>
          <Badge tone={questionsAvailable ? 'success' : 'neutral'}>
            {status.respostasGenerativasDisponiveis ? 'Generativo' : questionsAvailable ? 'Local' : 'Desabilitado'}
          </Badge>
        </header>

        {!status.respostasGenerativasDisponiveis && questionsAvailable && (
          <div className="assistant-disabled-note" role="status">
            <Icon name="shield" size={18} />
            <div><strong>Perguntas locais ativas</strong><p>As respostas usam somente seus totais agregados, sem chave externa, sem modelo generativo e sem histórico de conversa.</p></div>
          </div>
        )}

        {answer && (
          <div className="assistant-answer">
            <span><Icon name="sparkles" size={18} /></span>
            <div><strong>InvestMind AI</strong><p>{answer.resposta}</p><small>{answer.aviso}</small></div>
          </div>
        )}

        <form onSubmit={ask}>
          <label className="field">
            <span>Sua pergunta</span>
            <textarea
              aria-label="Sua pergunta"
              value={question}
              maxLength={500}
              rows={4}
              disabled={!questionsAvailable || submittingQuestion}
              placeholder="Ex.: Quanto gastei neste mês?"
              onChange={(event) => setQuestion(event.target.value)}
            />
          </label>
          <div className="assistant-chat-actions">
            <small>{question.length}/500 · não inclua senhas nem dados pessoais</small>
            <PrimaryButton
              type="submit"
              icon="sparkles"
              disabled={!questionsAvailable || !question.trim() || submittingQuestion}
            >
              {submittingQuestion ? 'Analisando…' : 'Enviar pergunta'}
            </PrimaryButton>
          </div>
        </form>
      </section>

      {showRevoke && (
        <Modal
          title="Gerenciar consentimento"
          description="A revogação interrompe novas análises até um novo aceite."
          size="small"
          onClose={() => setShowRevoke(false)}
        >
          <div className="confirm-content">
            <span className="confirm-icon"><Icon name="shield" size={24} /></span>
            <p>
              Nenhuma conversa foi armazenada. Seus registros financeiros
              permanecem intactos e isolados na sua conta.
            </p>
          </div>
          <FormError message={actionError} />
          <div className="form-actions">
            <SecondaryButton onClick={() => setShowRevoke(false)}>Manter ativo</SecondaryButton>
            <button className="button button--danger" type="button" disabled={submittingConsent} onClick={revokeConsent}>
              {submittingConsent ? 'Revogando…' : 'Revogar consentimento'}
            </button>
          </div>
        </Modal>
      )}
    </div>
  )
}
