import { useCallback, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { financeApi, type DashboardData } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon, type IconName } from '../components/Icon'
import { EmptyState, ErrorState, PageHeader } from '../components/ui'
import { useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, date, label, percent } from '../utils/format'

interface DashboardResource<T> {
  data: T | null
  loading: boolean
  error: string | null
  refresh: () => void
}

function ResourceContent<T>({ resource, loadingLabel, children }: {
  resource: DashboardResource<T>
  loadingLabel: string
  children: (data: T) => ReactNode
}) {
  if (resource.loading) return <div className="dashboard-section-loading" role="status">{loadingLabel}…</div>
  if (resource.error || resource.data === null) {
    return <ErrorState message={resource.error ?? 'Estes dados estão indisponíveis.'} onRetry={resource.refresh} />
  }
  return <>{children(resource.data)}</>
}

function DashboardMetric<T>({ resource, title, icon, tone, value, detail }: {
  resource: DashboardResource<T>
  title: string
  icon: IconName
  tone: string
  value: (data: T) => ReactNode
  detail: (data: T) => ReactNode
}) {
  const data = !resource.loading && !resource.error ? resource.data : null
  return (
    <article className="metric-card">
      <span className={`metric-icon metric-icon--${tone}`}><Icon name={icon} /></span>
      <div>
        <span>{title}</span>
        <strong>{resource.loading ? 'Carregando…' : data !== null ? value(data) : 'Indisponível'}</strong>
        <small>{resource.loading ? 'Aguardando dados' : data !== null ? detail(data) : (
          <button className="dashboard-metric-retry" type="button" aria-label={`Tentar novamente: ${title}`} onClick={resource.refresh}>Tentar novamente</button>
        )}</small>
      </div>
    </article>
  )
}

export function DashboardPage() {
  const { session } = useAuth()
  const token = session?.token
  const now = new Date()
  const year = now.getFullYear()
  const month = now.getMonth() + 1
  useDocumentTitle('Visão geral')

  const overview = useApiResource(useCallback(() => token
    ? financeApi.dashboard(token) : Promise.reject(new Error('Sessão indisponível')), [token]))
  const accounts = useApiResource(useCallback(() => token
    ? financeApi.contas(token) : Promise.reject(new Error('Sessão indisponível')), [token]))
  const transactions = useApiResource(useCallback(() => token
    ? financeApi.lancamentosPaginados(token, year, month, 0, 5) : Promise.reject(new Error('Sessão indisponível')),
  [token, year, month]))
  const categories = useApiResource(useCallback(() => token
    ? financeApi.gastosCategoria(token, year, month) : Promise.reject(new Error('Sessão indisponível')),
  [token, year, month]))
  const goals = useApiResource(useCallback(() => token
    ? financeApi.metas(token) : Promise.reject(new Error('Sessão indisponível')), [token]))

  return (
    <div className="page-stack dashboard-page">
      <PageHeader
        eyebrow="Resumo de hoje"
        title="Seu dinheiro em uma visão completa."
        description="Acompanhe o que entrou, o que saiu e onde sua evolução está acontecendo."
        action={<Link className="button button--primary" to="/app/transacoes"><Icon name="plus" size={17} />Novo lançamento</Link>}
      />

      <section className="dashboard-hero-grid" aria-label="Resumo de patrimônio e fluxo">
        <ResourceContent resource={overview} loadingLabel="Carregando patrimônio e fluxo mensal">
          {(dashboard: DashboardData) => {
            const totalFlow = Math.max(dashboard.receitasMes, dashboard.despesasMes, 1)
            const rateAvailable = dashboard.rentabilidadeCalculavel === true
              && Number.isFinite(dashboard.rentabilidadePercentual)
            return (
              <>
                <article className="patrimony-card">
                  <div className="patrimony-card-top">
                    <span>Patrimônio total</span>
                    <span className="secure-pill"><Icon name="shield" size={14} /> Protegido</span>
                  </div>
                  <strong>{currency(dashboard.patrimonioTotal)}</strong>
                  <div className={`patrimony-result${dashboard.lucroTotal < 0 ? ' negative' : ''}`}>
                    <Icon name={dashboard.lucroTotal >= 0 ? 'arrow-up' : 'arrow-down'} size={15} />
                    <span>{currency(Math.abs(dashboard.lucroTotal))} em resultado</span>
                    <b>{rateAvailable ? percent(dashboard.rentabilidadePercentual) : 'Rentabilidade indisponível'}</b>
                  </div>
                  <div className="patrimony-breakdown">
                    <div><span>Custo das posições abertas</span><strong>{currency(dashboard.valorInvestido)}</strong></div>
                    <div><span>Saldo livre no mês</span><strong>{currency(dashboard.saldoLivreMes)}</strong></div>
                  </div>
                  <span className="patrimony-orb patrimony-orb--one" />
                  <span className="patrimony-orb patrimony-orb--two" />
                </article>

                <article className="panel cashflow-card">
                  <header className="panel-header">
                    <div><span className="panel-kicker">Fluxo mensal</span><h2>Entradas e saídas</h2></div>
                    <Link to="/app/transacoes">Ver detalhes <Icon name="arrow-right" size={15} /></Link>
                  </header>
                  <div className="flow-bars">
                    <div className="flow-row">
                      <span className="flow-icon flow-icon--income"><Icon name="arrow-down" size={16} /></span>
                      <div><span>Receitas</span><strong>{currency(dashboard.receitasMes)}</strong></div>
                      <span className="flow-track"><i className="income" style={{ width: `${(dashboard.receitasMes / totalFlow) * 100}%` }} /></span>
                    </div>
                    <div className="flow-row">
                      <span className="flow-icon flow-icon--expense"><Icon name="arrow-up" size={16} /></span>
                      <div><span>Despesas</span><strong>{currency(dashboard.despesasMes)}</strong></div>
                      <span className="flow-track"><i className="expense" style={{ width: `${(dashboard.despesasMes / totalFlow) * 100}%` }} /></span>
                    </div>
                  </div>
                  <div className="cashflow-footer">
                    <div><span>Aportes</span><strong>{currency(dashboard.aportesMes)}</strong></div>
                    <div><span>Resgates</span><strong>{currency(dashboard.resgatesMes)}</strong></div>
                    <div><span>Ativos</span><strong>{dashboard.quantidadeAtivos}</strong></div>
                  </div>
                </article>
              </>
            )
          }}
        </ResourceContent>
      </section>

      <section className="metric-grid">
        <DashboardMetric resource={accounts} title="Saldo em contas" icon="wallet" tone="green"
          value={(contas) => currency(contas.reduce((sum, account) => sum + Number(account.saldoAtual), 0))}
          detail={(contas) => `${contas.length} ${contas.length === 1 ? 'conta ativa' : 'contas ativas'}`} />
        <DashboardMetric resource={overview} title="Resultado não realizado" icon="investments" tone="purple"
          value={(dashboard) => currency(dashboard.lucroNaoRealizado)}
          detail={(dashboard) => dashboard.rentabilidadeCalculavel === true && Number.isFinite(dashboard.rentabilidadePercentual)
            ? `${percent(dashboard.rentabilidadePercentual)} de rentabilidade`
            : 'Rentabilidade indisponível'} />
        <DashboardMetric resource={overview} title="Metas em andamento" icon="target" tone="orange"
          value={(dashboard) => dashboard.metasAtivas}
          detail={(dashboard) => `${dashboard.metasConcluidas} concluídas`} />
        <DashboardMetric resource={overview} title="Novos alertas" icon="bell" tone="blue"
          value={(dashboard) => dashboard.notificacoesNaoLidas}
          detail={() => <Link to="/app/notificacoes">Abrir central</Link>} />
      </section>

      <section className="dashboard-content-grid">
        <article className="panel transactions-panel">
          <header className="panel-header">
            <div><span className="panel-kicker">Movimentações</span><h2>Atividade recente</h2></div>
            <Link to="/app/transacoes">Ver todas <Icon name="arrow-right" size={15} /></Link>
          </header>
          <ResourceContent resource={transactions} loadingLabel="Carregando atividade recente">
            {(pagina) => pagina.items.length === 0 ? (
              <EmptyState icon="receipt" title="Seu mês começa aqui" description="Registre uma receita ou despesa para acompanhar seu fluxo." action={<Link className="text-action" to="/app/transacoes">Fazer primeiro lançamento</Link>} />
            ) : (
              <div className="transaction-list">
                {pagina.items.map((item) => {
                  const income = item.tipo === 'RECEITA' || item.tipo === 'TRANSFERENCIA_ENTRADA' || item.tipo === 'RESGATE'
                  return (
                    <div className="transaction-item" key={item.id}>
                      <span className={`transaction-symbol ${income ? 'income' : 'expense'}`}><Icon name={income ? 'arrow-down' : 'arrow-up'} size={16} /></span>
                      <div className="transaction-copy"><strong>{item.descricao}</strong><span>{label(item.categoria)} · {item.contaNome}</span></div>
                      <div className="transaction-value"><strong className={income ? 'positive' : ''}>{income ? '+' : '−'} {currency(item.valor)}</strong><span>{date(item.dataLancamento)}</span></div>
                    </div>
                  )
                })}
              </div>
            )}
          </ResourceContent>
        </article>

        <article className="panel categories-panel">
          <header className="panel-header"><div><span className="panel-kicker">Despesas</span><h2>Por categoria</h2></div>{!categories.loading && !categories.error && categories.data && <span className="panel-total">{currency(categories.data.reduce((sum, item) => sum + Number(item.valor), 0))}</span>}</header>
          <ResourceContent resource={categories} loadingLabel="Carregando despesas por categoria">
            {(gastos) => {
              const totalGastos = gastos.reduce((sum, item) => sum + Number(item.valor), 0)
              return gastos.length === 0 ? (
                <EmptyState icon="budget" title="Sem despesas no período" description="Quando você registrar gastos, a distribuição aparecerá aqui." />
              ) : (
                <div className="category-list">
                  {[...gastos].sort((a, b) => b.valor - a.valor).slice(0, 5).map((item, index) => (
                    <div className="category-item" key={item.categoria}>
                      <span className={`category-dot category-dot--${(index % 5) + 1}`} />
                      <div><div><strong>{label(item.categoria)}</strong><span>{totalGastos ? percent((item.valor / totalGastos) * 100) : '0%'}</span></div><span className="category-track"><i style={{ width: `${totalGastos ? (item.valor / totalGastos) * 100 : 0}%` }} /></span></div>
                      <strong>{currency(item.valor)}</strong>
                    </div>
                  ))}
                </div>
              )
            }}
          </ResourceContent>
        </article>
      </section>

      <section className="dashboard-bottom-grid">
        <article className="panel accounts-panel">
          <header className="panel-header"><div><span className="panel-kicker">Disponibilidade</span><h2>Minhas contas</h2></div><Link to="/app/contas">Gerenciar <Icon name="arrow-right" size={15} /></Link></header>
          <ResourceContent resource={accounts} loadingLabel="Carregando contas">
            {(contas) => contas.length === 0 ? <EmptyState icon="bank" title="Nenhuma conta cadastrada" description="Adicione sua primeira conta para consolidar os saldos." /> : (
              <div className="mini-account-grid">{contas.slice(0, 3).map((account) => <div className="mini-account" key={account.id}><span><Icon name={account.tipo === 'CAIXA' ? 'wallet' : 'bank'} size={18} /></span><div><strong>{account.nome}</strong><small>{account.instituicao || label(account.tipo)}</small></div><b className={account.saldoAtual < 0 ? 'negative' : ''}>{currency(account.saldoAtual)}</b></div>)}</div>
            )}
          </ResourceContent>
        </article>
        <article className="panel goals-panel">
          <header className="panel-header"><div><span className="panel-kicker">Planos</span><h2>Metas em foco</h2></div><Link to="/app/metas">Ver metas <Icon name="arrow-right" size={15} /></Link></header>
          <ResourceContent resource={goals} loadingLabel="Carregando metas">
            {(metas) => {
              const activeGoals = metas.filter((goal) => !goal.concluida).slice(0, 3)
              return activeGoals.length === 0 ? <EmptyState icon="target" title="Crie um objetivo" description="Transforme seus planos em metas mensuráveis." /> : (
                <div className="mini-goal-list">{activeGoals.map((goal) => <div className="mini-goal" key={goal.id}><div><span>{goal.nome}</span><strong>{percent(goal.percentualConcluido)}</strong></div><span className="goal-track"><i style={{ width: `${Math.min(goal.percentualConcluido, 100)}%` }} /></span><small>{currency(goal.valorAtual)} de {currency(goal.valorAlvo)}</small></div>)}</div>
              )
            }}
          </ResourceContent>
        </article>
      </section>
    </div>
  )
}
