import { useCallback, useMemo, useRef, useState, type FormEvent } from 'react'
import {
  financeApi,
  type CarteiraResumo,
  type EvolucaoCarteira,
  type Investimento,
  type InvestimentoPayload,
  type TipoAtivo,
} from '../api/finance'
import { ApiError } from '../api/http'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { MarketExplorer } from '../components/investments/MarketExplorer'
import { EmptyState, ErrorState, FormError, IconButton, LoadingState, Modal, PageHeader, PrimaryButton, SecondaryButton } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { useInvestmentWriteStatus } from '../hooks/useInvestmentWriteStatus'
import { currency, date, label, nowInput, percent, todayInput } from '../utils/format'
import { estimateInvestmentCents, formatInvestmentCents } from '../utils/investmentAmount'
import { confirmedCreatedInvestment, confirmedInvestmentMovement } from '../utils/investmentConfirmation'

type ManualInvestmentRequest =
  | { kind: 'asset'; body: InvestimentoPayload }
  | { kind: 'movement'; investmentId: number; body: Parameters<typeof financeApi.movimentarInvestimento>[2] }

const uncertainWriteMessage = 'A API respondeu à gravação, mas não confirmou os dados do registro. A operação pode ter ocorrido. Confira os registros da conta e da posição antes de tentar outra operação; para repetir, mantenha os mesmos dados.'

const assetTypes: TipoAtivo[] = ['ACAO', 'FII', 'ETF', 'BDR', 'RENDA_FIXA', 'CRIPTOMOEDA', 'OUTRO']
const marketTypes = new Set<TipoAtivo>(['ACAO', 'FII', 'ETF', 'BDR'])
const chartColors = ['#6c5ce7', '#14b88a', '#ff9f43', '#3b82f6', '#ef5da8', '#8b9bad', '#e15252']

function createIdempotencyKey() {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID()
  }
  return `invest-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function includeCurrentEvolution(
  evolution: EvolucaoCarteira[],
  summary: CarteiraResumo,
  today: string,
) {
  const current: EvolucaoCarteira = {
    data: today,
    patrimonioTotal: summary.patrimonioTotal,
    valorInvestido: summary.valorInvestido,
    lucroTotal: summary.lucroPrejuizo,
    rentabilidadePercentual: summary.rentabilidadePercentual,
  }
  return [
    ...evolution.filter((point) => point.data !== today),
    current,
  ].sort((first, second) => first.data.localeCompare(second.data))
}

export function InvestmentsPage() {
  const { session } = useAuth()
  const [modal, setModal] = useState<'asset' | 'movement' | null>(null)
  const [selected, setSelected] = useState<Investimento | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [attempted, setAttempted] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const idempotencyKey = useRef(createIdempotencyKey())
  const requestRef = useRef<ManualInvestmentRequest | null>(null)
  const submittingRef = useRef(false)
  const writeStatus = useInvestmentWriteStatus(session?.claims.id)
  const uncertainWrite = writeStatus.status !== null
  const [assetForm, setAssetForm] = useState({ ticker: '', tipo: 'ACAO' as TipoAtivo, quantidade: '', preco: '', data: todayInput(), contaId: '' })
  const [movementForm, setMovementForm] = useState({ tipo: 'COMPRA' as 'COMPRA' | 'VENDA', quantidade: '', preco: '', data: nowInput(), contaId: '' })
  useDocumentTitle('Investimentos')

  const loader = useCallback(async () => {
    if (!session) throw new Error('Sessão indisponível')
    const [summary, assets, distribution, evolution, accounts] = await Promise.all([
      financeApi.carteiraResumo(session.token), financeApi.investimentos(session.token),
      financeApi.carteiraDistribuicao(session.token), financeApi.carteiraEvolucao(session.token),
      financeApi.contas(session.token),
    ])
    const currentPointDate = todayInput()
    return {
      summary,
      assets,
      distribution,
      evolution: includeCurrentEvolution(evolution, summary, currentPointDate),
      currentPointDate,
      accounts,
    }
  }, [session])
  const { data, loading, error, refresh } = useApiResource(loader)

  const gradient = useMemo(() => {
    if (!data?.distribution.length) return '#edf0f4'
    const slices = data.distribution
      .map((item, index) => ({ index, percentual: Number(item.percentual) }))
      .filter((item) => Number.isFinite(item.percentual) && item.percentual > 0)
    const total = slices.reduce((sum, item) => sum + item.percentual, 0)
    if (total <= 0) return '#edf0f4'
    let cursor = 0
    const stops = slices.map((item, sliceIndex) => {
      const start = cursor
      cursor = sliceIndex === slices.length - 1
        ? 100
        : cursor + (item.percentual / total) * 100
      return `${chartColors[item.index % chartColors.length]} ${start}% ${cursor}%`
    })
    return `conic-gradient(${stops.join(', ')})`
  }, [data])
  const evolutionMax = Math.max(
    ...(data?.evolution.map((item) => Number(item.patrimonioTotal)) ?? []),
    1,
  )
  const activeWithoutQuote = data?.assets.filter((asset) => asset.quantidade > 0 && !asset.cotacaoAtualDisponivel) ?? []
  const withoutB3Quote = activeWithoutQuote.filter((asset) => marketTypes.has(asset.tipoAtivo)).length
  const withoutAutomaticSource = activeWithoutQuote.length - withoutB3Quote
  const activeAccounts = data?.accounts.filter((account) => account.ativa) ?? []
  const canEditPortfolio = !!data && !loading && !error && !submitting && !uncertainWrite
  const assetEstimate = estimateInvestmentCents(assetForm.quantidade, assetForm.preco)
  const movementEstimate = estimateInvestmentCents(movementForm.quantidade, movementForm.preco)
  const rateAvailable = data?.summary.rentabilidadeCalculavel === true
    && Number.isFinite(data.summary.rentabilidadePercentual)

  function openAsset() {
    if (!canEditPortfolio || !activeAccounts.length) return
    requestRef.current = null
    idempotencyKey.current = createIdempotencyKey()
    setAttempted(false)
    setAssetForm({ ticker: '', tipo: 'ACAO', quantidade: '', preco: '', data: todayInput(), contaId: String(activeAccounts[0].id) })
    setFormError(null)
    setModal('asset')
  }

  function openMovement(asset: Investimento, type: 'COMPRA' | 'VENDA') {
    if (!canEditPortfolio || !activeAccounts.length || (type === 'VENDA' && asset.quantidade <= 0)) return
    requestRef.current = null
    idempotencyKey.current = createIdempotencyKey()
    setAttempted(false)
    setSelected(asset)
    setMovementForm({ tipo: type, quantidade: '', preco: '', data: nowInput(), contaId: String(activeAccounts[0].id) })
    setFormError(null)
    setModal('movement')
  }

  function closeModal() {
    if (submittingRef.current) return
    requestRef.current = null
    setAttempted(false)
    setFormError(null)
    setModal(null)
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!session || submittingRef.current) return
    let request = requestRef.current
    if (!request) {
      if (!canEditPortfolio || !activeAccounts.length) return
      if (modal === 'asset' && assetEstimate !== null) {
        request = { kind: 'asset', body: {
          ticker: assetForm.ticker.trim().toUpperCase(), tipoAtivo: assetForm.tipo,
          quantidade: Number(assetForm.quantidade), precoMedio: Number(assetForm.preco),
          dataCompra: assetForm.data, contaId: Number(assetForm.contaId),
        } }
      } else if (modal === 'movement' && selected && movementEstimate !== null) {
        request = { kind: 'movement', investmentId: selected.id, body: {
          tipo: movementForm.tipo, quantidade: Number(movementForm.quantidade),
          precoUnitario: Number(movementForm.preco), dataMovimentacao: `${movementForm.data}:00`,
          contaId: Number(movementForm.contaId),
        } }
      } else return
      requestRef.current = request
      setAttempted(true)
    }

    submittingRef.current = true
    writeStatus.start()
    setSubmitting(true)
    setFormError(null)
    let uncertainSignaled = false
    try {
      if (request.kind === 'asset') {
        const response: unknown = await financeApi.criarInvestimento(session.token, request.body, idempotencyKey.current)
        if (!confirmedCreatedInvestment(response, request.body.ticker, request.body.tipoAtivo)) {
          uncertainSignaled = true
          writeStatus.uncertain()
          refresh()
          throw new Error(uncertainWriteMessage)
        }
      } else {
        const response: unknown = await financeApi.movimentarInvestimento(
          session.token, request.investmentId, request.body, idempotencyKey.current,
        )
        if (!confirmedInvestmentMovement(response, request.body)) {
          uncertainSignaled = true
          writeStatus.uncertain()
          refresh()
          throw new Error(uncertainWriteMessage)
        }
      }
      requestRef.current = null
      setAttempted(false)
      writeStatus.confirmed()
      setModal(null)
      refresh()
    } catch (reason) {
      if (reason instanceof ApiError && (reason.status === 400 || reason.status === 422)) {
        requestRef.current = null
        idempotencyKey.current = createIdempotencyKey()
        setAttempted(false)
        writeStatus.rejected()
      } else if (!uncertainSignaled) {
        writeStatus.uncertain()
        refresh()
      }
      setFormError(readableError(reason))
    } finally {
      submittingRef.current = false
      setSubmitting(false)
    }
  }

  async function analyze() {
    if (!session || !canEditPortfolio) return
    setSubmitting(true)
    setFormError(null)
    try { await financeApi.analisarCarteira(session.token); refresh() } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  async function deactivate(id: number) {
    if (!session || !canEditPortfolio) return
    setFormError(null)
    try { await financeApi.excluirInvestimento(session.token, id); refresh() } catch (reason) { setFormError(readableError(reason)) }
  }

  const correctionNotice = !attempted && uncertainWrite && !!formError && (
    <div className="receipt-disclaimer manual-confirmation-warning" role="status">
      <Icon name="warning" size={15} />
      <span>Um envio anterior pode ter sido registrado. Confira a conta e a posição antes de corrigir e enviar com uma nova chave.</span>
      <SecondaryButton disabled={loading || !!error} onClick={writeStatus.confirmed}>Já conferi os registros</SecondaryButton>
    </div>
  )

  return (
    <div className="page-stack">
      <PageHeader eyebrow="Construção de patrimônio" title="Investimentos" description="Explore ativos reais da B3 e mantenha sua carteira contábil integrada às contas." action={<div className="split-actions"><SecondaryButton icon="sparkles" onClick={() => void analyze()} disabled={!canEditPortfolio || !data?.assets.length}>Analisar carteira</SecondaryButton><PrimaryButton onClick={openAsset} disabled={!canEditPortfolio || !activeAccounts.length}>Adicionar manualmente</PrimaryButton></div>} />
      {formError && !modal && <div className="soft-warning"><Icon name="warning" size={16} />{formError}<button type="button" onClick={() => setFormError(null)}>Fechar</button></div>}
      {uncertainWrite && !modal && data && <div className="soft-warning" role="alert"><Icon name="warning" size={16} /><span>Uma gravação não confirmou seus dados ou ficou pendente nesta aba. A operação pode ter ocorrido: confira a conta e a posição antes de registrar outra.</span><button type="button" disabled={loading || !!error} onClick={writeStatus.confirmed}>Já conferi os registros</button></div>}
      <MarketExplorer />
      {loading && !data && <LoadingState label="Atualizando cotações e carteira…" />}
      {error && !data && <ErrorState message={error} onRetry={refresh} />}
      {loading && data && <div className="soft-warning" role="status"><Icon name="warning" size={16} />Atualizando a carteira. Os dados abaixo podem estar desatualizados; ações pausadas até a confirmação.</div>}
      {error && data && <div className="soft-warning" role="alert"><Icon name="warning" size={16} /><span>Não foi possível atualizar a carteira: {error}. Os dados abaixo são da última leitura confirmada; ações pausadas.</span><button type="button" onClick={refresh}>Tentar novamente</button></div>}
      {data && <>
        {activeAccounts.length === 0 && <div className="soft-warning"><Icon name="warning" size={16} />Cadastre ou ative uma conta financeira para registrar compras e vendas.</div>}
        {activeWithoutQuote.length > 0 && <div className="soft-warning" role="status"><Icon name="warning" size={16} /><span>{withoutB3Quote > 0 && `${withoutB3Quote} ${withoutB3Quote === 1 ? 'posição B3 sem cotação disponível' : 'posições B3 sem cotação disponível'} nesta lista. `}{withoutAutomaticSource > 0 && `${withoutAutomaticSource} ${withoutAutomaticSource === 1 ? 'posição sem fonte automática de cotação' : 'posições sem fonte automática de cotação'}. `}Essas posições usam o preço médio como referência contábil nesta lista. O resumo é consultado separadamente e pode usar cotações diferentes; os resultados não comprovam retornos de mercado.</span></div>}
        <section className="investment-hero-grid">
          <article className="portfolio-card">
            <span>Valor de referência da carteira</span>
            <strong>{currency(data.summary.valorAtualInvestimentos)}</strong>
            <div className={data.summary.lucroPrejuizo >= 0 ? 'positive' : 'negative'}>
              <Icon name={data.summary.lucroPrejuizo >= 0 ? 'arrow-up' : 'arrow-down'} size={15} />
              {currency(Math.abs(data.summary.lucroPrejuizo))} ({rateAvailable
                ? percent(data.summary.rentabilidadePercentual) : 'Rentabilidade indisponível'})
            </div>
            <small className="portfolio-source-note">O resumo usa cotação B3 quando disponível e preço médio nos demais casos, em consulta separada da lista e da distribuição. O resultado inclui lucro realizado; não é retorno de mercado verificado. Sem custo de posições abertas, não há denominador para o percentual.</small>
            <div className="portfolio-card-footer">
              <div><span>Custo das posições abertas</span><strong>{currency(data.summary.valorInvestido)}</strong></div>
              <div><span>Lucro realizado</span><strong>{currency(data.summary.lucroRealizado)}</strong></div>
              <div><span>Ativos</span><strong>{data.summary.quantidadeAtivos}</strong></div>
            </div>
            <span className="portfolio-lines" />
          </article>
          <article className="panel allocation-card"><header className="panel-header"><div><span className="panel-kicker">Alocação</span><h2>Distribuição da carteira</h2></div></header>{data.distribution.length === 0 ? <EmptyState icon="budget" title="Sem distribuição" description="Adicione ativos para visualizar sua alocação." /> : <div className="allocation-content"><div className="donut-chart" style={{ background: gradient }}><span><strong>{data.summary.quantidadeAtivos}</strong><small>ativos</small></span></div><div className="allocation-legend">{data.distribution.map((item, index) => <div key={item.tipo}><span style={{ background: chartColors[index % chartColors.length] }} /><div><strong>{label(item.tipo)}</strong><small>{currency(item.valor)}</small></div><b>{percent(item.percentual)}</b></div>)}</div></div>}</article>
        </section>

        {data.assets.length === 0 ? <div className="panel"><EmptyState icon="investments" title="Sua carteira começa com o primeiro ativo" description="Cadastre uma posição inicial. O valor da compra será debitado da conta escolhida." action={<PrimaryButton onClick={openAsset} disabled={!canEditPortfolio || !activeAccounts.length}>Adicionar ativo</PrimaryButton>} /></div> : (
          <section className="panel data-panel">
            <header className="panel-header"><div><span className="panel-kicker">Posições</span><h2>Meus ativos</h2></div><span className="quote-note"><span /> Cotação B3 quando disponível</span></header>
            <p className="investment-source-note investment-table-note">Valores e resultados abaixo são da posição atual (não incluem lucro realizado); preço médio sem cotação não confirma desempenho de mercado.</p>
            <div className="responsive-table"><table>
              <thead><tr><th>Ativo</th><th>Quantidade</th><th>Preço médio</th><th>Preço de referência</th><th>Valor da posição</th><th>Resultado da posição</th><th /></tr></thead>
              <tbody>{data.assets.map((asset) => <tr key={asset.id}>
                <td><div className="asset-cell"><span>{asset.ticker.slice(0, 2)}</span><div><strong>{asset.ticker}</strong><small>{asset.nome || label(asset.tipoAtivo)}</small></div></div></td>
                <td>{new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 8 }).format(asset.quantidade)}{asset.quantidade === 0 && <small>Sem posição</small>}</td>
                <td>{currency(asset.precoMedio)}</td>
                <td>{currency(asset.precoAtual)}<small>{asset.cotacaoAtualDisponivel && marketTypes.has(asset.tipoAtivo)
                  ? 'Cotação B3 disponível'
                  : marketTypes.has(asset.tipoAtivo)
                    ? 'Preço médio · sem cotação B3'
                    : 'Preço médio · sem fonte automática'}</small></td>
                <td><strong>{currency(asset.valorAtual)}</strong></td>
                <td><strong className={asset.lucroPrejuizo >= 0 ? 'positive' : 'negative'}>{currency(asset.lucroPrejuizo)}</strong><small className={asset.rentabilidadePercentual >= 0 ? 'positive' : 'negative'} title={asset.quantidade > 0 && asset.precoMedio > 0 ? undefined : 'Sem custo de posição aberta para calcular percentual'}>{asset.quantidade > 0 && asset.precoMedio > 0 && Number.isFinite(asset.rentabilidadePercentual) ? percent(asset.rentabilidadePercentual) : <>—<span className="sr-only"> Percentual indisponível sem custo de posição aberta</span></>}</small></td>
                <td><div className="row-actions"><button type="button" className="mini-action buy" disabled={!canEditPortfolio || !activeAccounts.length} onClick={() => openMovement(asset, 'COMPRA')}>Comprar</button><button type="button" className="mini-action sell" disabled={!canEditPortfolio || !activeAccounts.length || asset.quantidade <= 0} onClick={() => openMovement(asset, 'VENDA')}>Vender</button>{asset.quantidade === 0 && <IconButton label="Desativar ativo" icon="trash" danger disabled={!canEditPortfolio} onClick={() => void deactivate(asset.id)} />}</div></td>
              </tr>)}</tbody>
            </table></div>
          </section>
        )}

        {!!data.evolution.length && <section className="panel evolution-panel"><header className="panel-header"><div><span className="panel-kicker">Histórico contábil</span><h2>Evolução patrimonial</h2></div></header><p className="investment-source-note">Patrimônio = contas + investimentos − faturas. Datas anteriores são snapshots contábeis; o ponto de hoje vem do resumo atual e substitui o snapshot de hoje, se houver. Podem usar preço médio sem cotação; não são preços históricos de mercado.</p><div className="evolution-bars">{data.evolution.slice(-18).map((point) => {
          const source = point.data === data.currentPointDate ? 'resumo atual da carteira' : 'snapshot contábil'
          const description = `${date(point.data)} — ${currency(point.patrimonioTotal)} · ${source}`
          return <div key={point.data} role="img" aria-label={description} title={description}><i style={{ height: `${Math.max((point.patrimonioTotal / evolutionMax) * 100, 4)}%` }} /><span>{date(point.data).slice(0, 5)}</span></div>
        })}</div></section>}
      </>}

      {modal === 'asset' && <Modal title="Adicionar ativo" description="A posição inicial gera uma compra e debita a conta selecionada." onClose={closeModal}><form className="resource-form" onSubmit={submit}><FormError message={formError} /><p className="investment-source-note investment-form-note">Use quantidade decimal até 8 casas e preço até 4 casas, sem notação científica.</p>{correctionNotice}{attempted && formError && <div className="receipt-disclaimer"><Icon name="warning" size={15} />A tentativa anterior pode ter sido registrada. Para repetir, o mesmo pedido e a mesma chave serão usados; confira os registros antes de iniciar outro.</div>}<fieldset className="manual-request-fields" disabled={attempted}><div className="form-row"><label className="field"><span>Ticker ou identificador</span><input value={assetForm.ticker} onChange={(event) => setAssetForm({ ...assetForm, ticker: event.target.value.toUpperCase() })} placeholder="Ex.: PETR4" required autoFocus /></label><label className="field"><span>Tipo de ativo</span><select value={assetForm.tipo} onChange={(event) => setAssetForm({ ...assetForm, tipo: event.target.value as TipoAtivo })}>{assetTypes.map((type) => <option key={type} value={type}>{label(type)}</option>)}</select></label></div><div className="form-row"><label className="field"><span>Quantidade</span><input type="number" min="0.00000001" step="0.00000001" value={assetForm.quantidade} onChange={(event) => setAssetForm({ ...assetForm, quantidade: event.target.value })} required /></label><label className="field"><span>Preço de compra</span><div className="input-prefix"><span>R$</span><input type="number" min="0.0001" step="0.0001" value={assetForm.preco} onChange={(event) => setAssetForm({ ...assetForm, preco: event.target.value })} required /></div></label></div><div className="form-row"><label className="field"><span>Data da compra</span><input type="date" max={todayInput()} value={assetForm.data} onChange={(event) => setAssetForm({ ...assetForm, data: event.target.value })} required /></label><label className="field"><span>Conta de origem</span><select value={assetForm.contaId} onChange={(event) => setAssetForm({ ...assetForm, contaId: event.target.value })} required><option value="">Selecione</option>{activeAccounts.map((account) => <option key={account.id} value={account.id}>{account.nome} — {currency(account.saldoAtual)}</option>)}</select></label></div><div className="calculated-hint"><Icon name="sparkles" size={17} /><span>Valor estimado da operação</span><strong>{assetEstimate === null ? '—' : formatInvestmentCents(assetEstimate)}</strong></div></fieldset><div className="form-actions"><SecondaryButton type="button" disabled={submitting} onClick={closeModal}>Cancelar</SecondaryButton><PrimaryButton type="submit" disabled={submitting || (!attempted && (!canEditPortfolio || assetEstimate === null))}>{submitting ? 'Adicionando…' : 'Adicionar à carteira'}</PrimaryButton></div></form></Modal>}

      {modal === 'movement' && selected && <Modal title={`${movementForm.tipo === 'COMPRA' ? 'Comprar' : 'Vender'} ${selected.ticker}`} description={`Posição atual: ${new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 8 }).format(selected.quantidade)} unidades.`} onClose={closeModal}><form className="resource-form" onSubmit={submit}><FormError message={formError} /><p className="investment-source-note investment-form-note">Use quantidade decimal até 8 casas e preço até 4 casas, sem notação científica.</p>{correctionNotice}{attempted && formError && <div className="receipt-disclaimer"><Icon name="warning" size={15} />A tentativa anterior pode ter sido registrada. Para repetir, o mesmo pedido e a mesma chave serão usados; confira os registros antes de iniciar outro.</div>}<fieldset className="manual-request-fields" disabled={attempted}><div className="type-selector" role="group" aria-label="Tipo da movimentação"><button type="button" aria-pressed={movementForm.tipo === 'COMPRA'} className={movementForm.tipo === 'COMPRA' ? 'active income' : ''} onClick={() => setMovementForm({ ...movementForm, tipo: 'COMPRA' })}>Comprar</button><button type="button" aria-pressed={movementForm.tipo === 'VENDA'} className={movementForm.tipo === 'VENDA' ? 'active expense' : ''} disabled={selected.quantidade <= 0} onClick={() => setMovementForm({ ...movementForm, tipo: 'VENDA' })}>Vender</button></div><div className="form-row"><label className="field"><span>Quantidade</span><input type="number" min="0.00000001" max={movementForm.tipo === 'VENDA' ? selected.quantidade : undefined} step="0.00000001" value={movementForm.quantidade} onChange={(event) => setMovementForm({ ...movementForm, quantidade: event.target.value })} required /></label><label className="field"><span>Preço unitário informado</span><div className="input-prefix"><span>R$</span><input type="number" min="0.0001" step="0.0001" value={movementForm.preco} onChange={(event) => setMovementForm({ ...movementForm, preco: event.target.value })} required /></div></label></div><label className="field"><span>Conta financeira</span><select value={movementForm.contaId} onChange={(event) => setMovementForm({ ...movementForm, contaId: event.target.value })} required>{activeAccounts.map((account) => <option key={account.id} value={account.id}>{account.nome}</option>)}</select></label><label className="field"><span>Data e hora</span><input type="datetime-local" value={movementForm.data} onChange={(event) => setMovementForm({ ...movementForm, data: event.target.value })} required /></label><p className="investment-source-note investment-form-note">Informe o preço que deseja registrar. Cotação e preço médio são referências, não ordens executadas pelo InvestMind.</p><div className="calculated-hint"><Icon name="chart" size={17} /><span>Valor da operação</span><strong>{movementEstimate === null ? '—' : formatInvestmentCents(movementEstimate)}</strong></div></fieldset><div className="form-actions"><SecondaryButton type="button" disabled={submitting} onClick={closeModal}>Cancelar</SecondaryButton><PrimaryButton type="submit" disabled={submitting || (!attempted && (!canEditPortfolio || movementEstimate === null))}>{submitting ? 'Confirmando…' : 'Confirmar operação'}</PrimaryButton></div></form></Modal>}
    </div>
  )
}
