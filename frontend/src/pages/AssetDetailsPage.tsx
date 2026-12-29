import { useCallback, useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import {
  financeApi,
  type MercadoHistorico,
  type MercadoHistoricoPonto,
  type MovimentacaoInvestimento,
} from '../api/finance'
import { ApiError } from '../api/http'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { InvestmentOperationFlow } from '../components/investments/InvestmentOperationFlow'
import { InvestmentMovementsPanel } from '../components/investments/InvestmentMovementsPanel'
import { PriceChart } from '../components/investments/PriceChart'
import { EmptyState, ErrorState, LoadingState, PrimaryButton, SecondaryButton } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { useInvestmentWriteStatus } from '../hooks/useInvestmentWriteStatus'
import { compactCurrency, currency, dateTime, label, percent } from '../utils/format'
import { validInvestmentMovement } from '../utils/investmentMovements'

type OperationMode = 'COMPRA' | 'VENDA'
type HistoryPeriod = '1M' | '3M'

function updateLabel(value: string | null) {
  if (!value) return 'Horário da cotação não informado'
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return 'Horário da cotação não informado'
  return `Cotação de ${new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(parsed)}`
}

function number(value: number | null) {
  if (value == null) return '—'
  return new Intl.NumberFormat('pt-BR', { notation: 'compact', maximumFractionDigits: 1 }).format(value)
}

function confirmedHistory(response: MercadoHistorico, ticker: string, period: HistoryPeriod) {
  if (!response || response.ticker?.toUpperCase() !== ticker.toUpperCase()
    || response.periodo !== period || response.intervalo !== '1d'
    || !Array.isArray(response.pontos)) {
    throw new Error('A série recebida não corresponde ao ativo e período solicitados.')
  }
  const byDate = new Map<string, MercadoHistoricoPonto>()
  for (const point of response.pontos) {
    const day = point?.data
    const price = point?.fechamentoAjustado ?? point?.fechamento
    if (typeof day !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(day)
      || Number.isNaN(Date.parse(`${day}T00:00:00Z`))
      || new Date(`${day}T00:00:00Z`).toISOString().slice(0, 10) !== day
      || typeof price !== 'number' || !Number.isFinite(price) || price <= 0) continue
    byDate.set(day, point)
  }
  if (!byDate.size) throw new Error('A fonte não entregou preços válidos para este período.')
  return { ...response, pontos: [...byDate.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([, point]) => point) }
}

export function AssetDetailsPage() {
  const { ticker = '' } = useParams()
  const navigate = useNavigate()
  const { session, signOut } = useAuth()
  const [period, setPeriod] = useState<HistoryPeriod>('3M')
  const historyKey = `${ticker}:${period}`
  const [historyState, setHistoryState] = useState<{
    key: string
    data: MercadoHistorico | null
    error: string | null
  }>({ key: '', data: null, error: null })
  const [historyAttempt, setHistoryAttempt] = useState(0)
  const [movementRevision, setMovementRevision] = useState(0)
  const [fallbackAttempt, setFallbackAttempt] = useState(0)
  const [fallbackState, setFallbackState] = useState<{
    key: string
    data: MovimentacaoInvestimento[] | null
    error: string | null
  }>({ key: '', data: null, error: null })
  const [operation, setOperation] = useState<OperationMode | null>(null)
  const [accountsAttempt, setAccountsAttempt] = useState(0)
  const [accountsState, setAccountsState] = useState<{
    key: string
    accounts: Awaited<ReturnType<typeof financeApi.contas>>
    error: string | null
  }>({ key: '', accounts: [], error: null })
  const writeStatus = useInvestmentWriteStatus(session?.claims.id)
  useDocumentTitle(ticker ? `${ticker.toUpperCase()} · Investimentos` : 'Detalhes do ativo')

  const loader = useCallback(async () => {
    if (!session || !ticker) throw new Error('Ativo ou sessão indisponível.')
    const asset = await financeApi.detalheMercado(session.token, ticker)
    return { requestedTicker: ticker, asset }
  }, [session, ticker])
  const { data, loading, error, refresh } = useApiResource(loader)
  const currentData = data?.requestedTicker === ticker ? data : null
  const accounts = accountsState.key === ticker ? accountsState.accounts : []
  const accountsError = accountsState.key === ticker ? accountsState.error : null
  const accountsLoading = accountsState.key !== ticker
  const history = historyState.key === historyKey ? historyState.data : null
  const historyError = historyState.key === historyKey ? historyState.error : null
  const historyLoading = historyState.key !== historyKey
  const investmentId = currentData?.asset.investimentoId
  const fallbackKey = `${ticker}:${investmentId ?? 'none'}:${movementRevision}:${fallbackAttempt}`
  const needsAccounting = historyError !== null && investmentId != null

  useEffect(() => {
    if (!session || !ticker) return
    let active = true
    financeApi.contas(session.token)
      .then((items) => {
        if (active) setAccountsState({ key: ticker, accounts: items.filter((item) => item.ativa), error: null })
      })
      .catch((reason: unknown) => {
        if (!active) return
        if (reason instanceof ApiError && reason.status === 401) signOut()
        else setAccountsState({ key: ticker, accounts: [], error: readableError(reason) })
      })
    return () => { active = false }
  }, [accountsAttempt, session, signOut, ticker])

  useEffect(() => {
    if (!session || !ticker) return
    let active = true
    const controller = new AbortController()
    financeApi.historicoMercado(session.token, ticker, period, controller.signal)
      .then((response) => {
        if (active) setHistoryState({ key: historyKey, data: confirmedHistory(response, ticker, period), error: null })
      })
      .catch((reason: unknown) => {
        if (active && reason instanceof ApiError && reason.status === 401) signOut()
        else if (active) {
          setHistoryState({ key: historyKey, data: null, error: readableError(reason) })
        }
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [historyAttempt, historyKey, period, session, signOut, ticker])

  useEffect(() => {
    if (!needsAccounting || !session || investmentId == null || fallbackState.key === fallbackKey) return
    let active = true
    financeApi.movimentacoesInvestimento(session.token, investmentId)
      .then((movements) => {
        if (!active) return
        if (!Array.isArray(movements) || !movements.every(validInvestmentMovement)) {
          throw new Error('A API não confirmou o histórico contábil completo.')
        }
        setFallbackState({ key: fallbackKey, data: movements, error: null })
      })
      .catch((reason: unknown) => {
        if (active && reason instanceof ApiError && reason.status === 401) signOut()
        else if (active) setFallbackState({ key: fallbackKey, data: null, error: readableError(reason) })
      })
    return () => { active = false }
  }, [fallbackKey, fallbackState.key, investmentId, needsAccounting, session, signOut])

  function retryHistory() {
    setHistoryState({ key: '', data: null, error: null })
    setHistoryAttempt((current) => current + 1)
  }

  if (loading && !currentData) return <LoadingState label="Carregando cotação e posição…" />
  if (error && !currentData) return <ErrorState message={error} onRetry={refresh} />
  if (!session) return <ErrorState message="Sessão indisponível." onRetry={refresh} />
  if (!currentData) return null

  const { asset } = currentData
  const uncertainWrite = writeStatus.status !== null
  const positive = (asset.variacaoPercentual ?? 0) >= 0
  const canSell = asset.investimentoId != null && asset.quantidadeCarteira > 0
  const fallbackLoading = needsAccounting && fallbackState.key !== fallbackKey
  const fallbackError = needsAccounting && fallbackState.key === fallbackKey ? fallbackState.error : null
  const confirmedMovements = needsAccounting && fallbackState.key === fallbackKey ? fallbackState.data : null
  const accountingPoints: MercadoHistoricoPonto[] = [...(confirmedMovements ?? [])]
    .sort((first, second) => first.dataMovimentacao.localeCompare(second.dataMovimentacao) || first.id - second.id)
    .map((movement) => ({
      data: movement.dataMovimentacao.slice(0, 10),
      abertura: null,
      maxima: null,
      minima: null,
      fechamento: movement.precoUnitario,
      fechamentoAjustado: null,
      volume: null,
    }))
  const fallbackPoints: MercadoHistoricoPonto[] = fallbackLoading || fallbackError ? [] : accountingPoints.length > 0
    ? accountingPoints
    : asset.preco == null
      ? []
      : [{
           data: asset.cotacaoDetalhadaDisponivel && asset.atualizadoEm
             && !Number.isNaN(Date.parse(asset.atualizadoEm))
             ? new Date(asset.atualizadoEm).toISOString().slice(0, 10) : '',
          abertura: null,
          maxima: null,
          minima: null,
          fechamento: asset.preco,
          fechamentoAjustado: null,
          volume: null,
        }]

  return (
    <div className="page-stack asset-details-page">
      <button type="button" className="back-link" onClick={() => navigate('/app/investimentos')}><Icon name="chevron-left" size={16} />Voltar para investimentos</button>
      {uncertainWrite && !operation && <div className="soft-warning" role="alert"><Icon name="warning" size={16} /><span>A resposta de um registro não confirmou os dados do comprovante ou ficou pendente nesta aba. A operação pode ter ocorrido: confira o histórico antes de registrar outra.</span><button type="button" disabled={loading || !!error} onClick={writeStatus.confirmed}>Já conferi o histórico</button></div>}
      {loading && <div className="soft-warning" role="status"><Icon name="warning" size={16} />Reconsultando o ativo. Os dados abaixo podem estar desatualizados; novos registros pausados até a confirmação.</div>}
      {error && <div className="soft-warning" role="alert"><Icon name="warning" size={16} />Não foi possível atualizar o ativo: {error}. Os dados abaixo podem estar desatualizados.<button type="button" onClick={refresh}>Tentar novamente</button></div>}

      <section className="asset-quote-hero">
        <div className="asset-identity">
          <span>{asset.ticker.slice(0, 2)}</span>
          <div><small>{label(asset.tipoAtivo)} · B3</small><h1>{asset.ticker}</h1><p>{asset.nomeLongo ?? asset.nome ?? 'Nome não informado pela fonte'}</p></div>
        </div>
        <div className="asset-live-price">
          <small>{updateLabel(asset.atualizadoEm)}</small>
          <strong>{asset.preco == null ? 'Cotação indisponível' : currency(asset.preco)}</strong>
          {asset.variacaoPercentual != null && <span className={positive ? 'positive' : 'negative'}><Icon name={positive ? 'arrow-up' : 'arrow-down'} size={15} />{asset.variacao != null && currency(Math.abs(asset.variacao))} · {percent(Math.abs(asset.variacaoPercentual))}</span>}
        </div>
        <div className="asset-actions">
          <PrimaryButton icon="plus" onClick={() => setOperation('COMPRA')} disabled={loading || !!error || uncertainWrite || !accounts.length}>Registrar compra</PrimaryButton>
          <SecondaryButton icon="arrow-down" onClick={() => setOperation('VENDA')} disabled={loading || !!error || uncertainWrite || !accounts.length || !canSell}>Registrar venda</SecondaryButton>
        </div>
      </section>

      <div className="accounting-notice"><Icon name="shield" size={18} /><div><strong>Gestão e registro, não corretagem</strong><span>Preços são informativos. Compras e vendas registradas aqui não são enviadas à B3 nem a uma instituição financeira.</span></div></div>

      {asset.cotacaoDetalhadaDisponivel === false && (
        <div className="soft-warning" role="status">
          <Icon name="warning" size={16} />
          A fonte disponibilizou apenas a cotação resumida deste ativo. Você ainda pode registrar compras e vendas com o preço e a data que informar.
        </div>
      )}

        {accountsLoading && <div className="soft-warning" role="status"><Icon name="warning" size={16} />Carregando contas para registrar operações…</div>}
        {accountsError && <div className="soft-warning" role="alert"><Icon name="warning" size={16} />Contas indisponíveis: {accountsError}. O detalhe e o gráfico continuam disponíveis; operações pausadas.<button type="button" onClick={() => { setAccountsState({ key: '', accounts: [], error: null }); setAccountsAttempt((attempt) => attempt + 1) }}>Tentar novamente as contas</button></div>}
        {!accountsLoading && !accountsError && !accounts.length && <div className="soft-warning"><Icon name="warning" size={16} />Cadastre uma conta financeira antes de registrar operações.</div>}

      <section className="asset-content-grid">
        <article className="panel asset-chart-panel">
          <header className="panel-header">
            <div><span className="panel-kicker">{historyError ? 'Histórico de mercado indisponível' : 'Histórico de mercado'}</span><h2>Evolução do preço</h2></div>
            <div className="chart-periods" role="group" aria-label="Período do histórico">
              {(['1M', '3M'] as HistoryPeriod[]).map((value) => <button type="button" key={value} className={period === value ? 'active' : undefined} aria-pressed={period === value} onClick={() => setPeriod(value)}>{value}</button>)}
            </div>
          </header>
          {historyLoading && <div className="chart-loading" role="status">Atualizando histórico…</div>}
          {!historyLoading && historyError && <>
            <div className="chart-fallback-note" role="status">
              <Icon name="warning" size={17} />
              <span>{fallbackLoading
                ? 'A série de mercado não foi entregue. Confirmando o histórico contábil completo para o gráfico…'
                : fallbackError
                  ? 'A série de mercado não foi entregue e o histórico contábil completo não foi confirmado. Nenhuma página parcial será usada como gráfico.'
                  : accountingPoints.length > 0
                ? 'A série de mercado não foi entregue. O gráfico abaixo usa somente os preços informados nas suas operações e não representa a cotação histórica.'
                : fallbackPoints.length > 0
                  ? 'A série de mercado não foi entregue. O gráfico mostra somente a cotação atual disponível, sem inventar pontos históricos.'
                  : historyError}</span>
              <button type="button" onClick={retryHistory}>Tentar novamente</button>
            </div>
            {fallbackLoading && <div className="chart-loading" role="status">Carregando registros contábeis…</div>}
            {fallbackError && <div className="chart-error" role="alert">{fallbackError}<button type="button" onClick={() => setFallbackAttempt((attempt) => attempt + 1)}>Tentar novamente os registros</button></div>}
            {fallbackPoints.length > 0
              ? <PriceChart points={fallbackPoints} ticker={asset.ticker} source={accountingPoints.length > 0 ? 'operacoes' : 'cotacao'} />
              : !fallbackLoading && !fallbackError && <div className="chart-error"><Icon name="warning" size={17} />Histórico indisponível para este ativo.</div>}
          </>}
          {!historyLoading && !historyError && history && <PriceChart points={history.pontos} ticker={asset.ticker} />}
          {history?.atualizadoEm && <small className="chart-source">Fonte: brapi · consulta em {dateTime(history.atualizadoEm)}</small>}
          {!historyLoading && historyError && fallbackPoints.length > 0 && <small className="chart-source">Fonte do fallback: {accountingPoints.length > 0 ? 'registros contábeis completos recebidos da API' : 'cotação resumida atual'}.</small>}
        </article>

        <aside className="panel position-card">
          <span className="panel-kicker">Sua posição</span>
          <h2>{asset.quantidadeCarteira > 0 ? 'Ativo em carteira' : 'Você ainda não possui este ativo'}</h2>
          <div className="position-quantity"><span>Quantidade registrada</span><strong>{asset.quantidadeCarteira.toLocaleString('pt-BR', { maximumFractionDigits: 8 })}</strong></div>
          {asset.preco != null && <div className="position-market-value"><span>Valor indicativo</span><strong>{currency(asset.quantidadeCarteira * asset.preco)}</strong></div>}
          <p>{asset.preco == null ? 'Sem cotação disponível: o valor indicativo desta posição não pode ser calculado.' : 'O valor usa a última cotação disponível e pode divergir do preço efetivo informado nas suas operações.'}</p>
        </aside>
      </section>

      <section className="asset-metrics" aria-label="Indicadores do ativo">
        <article><span>Abertura</span><strong>{asset.abertura == null ? '—' : currency(asset.abertura)}</strong></article>
        <article><span>Máxima do dia</span><strong>{asset.maximaDia == null ? '—' : currency(asset.maximaDia)}</strong></article>
        <article><span>Mínima do dia</span><strong>{asset.minimaDia == null ? '—' : currency(asset.minimaDia)}</strong></article>
        <article><span>Fechamento anterior</span><strong>{asset.fechamentoAnterior == null ? '—' : currency(asset.fechamentoAnterior)}</strong></article>
        <article><span>Faixa de 52 semanas</span><strong>{asset.minima52Semanas == null || asset.maxima52Semanas == null ? '—' : `${currency(asset.minima52Semanas)} – ${currency(asset.maxima52Semanas)}`}</strong></article>
        <article><span>Volume</span><strong>{number(asset.volume)}</strong></article>
        <article><span>Valor de mercado</span><strong>{asset.valorMercado == null ? '—' : compactCurrency(asset.valorMercado)}</strong></article>
      </section>

      <section className="panel asset-history-panel">
        <header className="panel-header"><div><span className="panel-kicker">Registros contábeis</span><h2>Histórico na sua carteira</h2></div></header>
        {asset.investimentoId == null ? <EmptyState icon="receipt" title="Nenhuma operação registrada" description="Quando você confirmar uma compra, ela aparecerá aqui com os dados informados." /> : (
          <InvestmentMovementsPanel key={`${ticker}:${asset.investimentoId}:${movementRevision}`} token={session.token} investmentId={asset.investimentoId} />
        )}
      </section>

      {operation && (
        <InvestmentOperationFlow
          asset={asset}
          accounts={accounts}
          mode={operation}
          onClose={() => setOperation(null)}
          onWriteStarted={writeStatus.start}
          onWriteRejected={writeStatus.rejected}
          unresolvedWrite={uncertainWrite}
          onAcknowledgedWrite={writeStatus.confirmed}
          onCompleted={() => { writeStatus.confirmed(); setMovementRevision((revision) => revision + 1); refresh() }}
          onUncertainWrite={() => { writeStatus.uncertain(); setMovementRevision((revision) => revision + 1); refresh() }}
          updateStatus={loading ? 'loading' : error ? 'error' : 'ready'}
          onRetryUpdate={refresh}
        />
      )}
    </div>
  )
}
