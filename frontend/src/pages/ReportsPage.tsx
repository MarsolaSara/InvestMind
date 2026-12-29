import { useCallback, useState } from 'react'
import { financeApi, type GastoCategoria, type ResumoMensal } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { EmptyState, ErrorState, MonthPicker, PageHeader, SecondaryButton } from '../components/ui'
import { useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, label, monthName } from '../utils/format'
import { buildMonthlyReportCsv, canExportMonthlyReport, comparisonFields, differenceInCents } from '../utils/monthlyReport'

interface Resource<T> {
  data: T | null
  loading: boolean
  error: string | null
  refresh: () => void
}

function signedCurrency(cents: number) {
  const prefix = cents > 0 ? '+ ' : cents < 0 ? '− ' : ''
  return `${prefix}${currency(Math.abs(cents) / 100)}`
}

function confirmSummary(value: unknown, year: number, month: number): ResumoMensal {
  const invalid = () => new Error('A API não confirmou o resumo desta competência. Tente novamente.')
  if (!value || typeof value !== 'object') throw invalid()
  const record = value as Record<string, unknown>
  if (record.ano !== year || record.mes !== month) throw invalid()
  for (const field of ['receitas', 'despesas', 'aportes', 'resgates', 'investimentoLiquido', 'saldoLivre']) {
    const amount = record[field]
    if (typeof amount !== 'number' || !Number.isFinite(amount)) throw invalid()
    if (field !== 'investimentoLiquido' && field !== 'saldoLivre' && amount < 0) throw invalid()
  }
  return value as ResumoMensal
}

function confirmCategories(value: unknown): GastoCategoria[] {
  const invalid = () => new Error('A API não confirmou as despesas por categoria. Tente novamente.')
  if (!Array.isArray(value)) throw invalid()
  const seen = new Set<string>()
  for (const item of value) {
    if (!item || typeof item !== 'object') throw invalid()
    const category = item as Record<string, unknown>
    if (typeof category.categoria !== 'string' || !category.categoria.trim()
      || seen.has(category.categoria) || typeof category.valor !== 'number'
      || !Number.isFinite(category.valor) || category.valor < 0) throw invalid()
    seen.add(category.categoria)
  }
  return value as GastoCategoria[]
}

function SummaryPanel({ title, year, month, resource }: {
  title: string
  year: number
  month: number
  resource: Resource<ResumoMensal>
}) {
  return (
    <article className="panel report-summary">
      <header className="panel-header">
        <div><span className="panel-kicker">{title}</span><h2>{monthName(year, month)}</h2></div>
      </header>
      {resource.loading ? <div className="report-loading" role="status">Carregando resumo…</div>
        : resource.error || !resource.data
          ? <ErrorState message={resource.error ?? 'Resumo indisponível.'} onRetry={resource.refresh} />
          : <dl className="report-metrics">
            <div><dt>Receitas</dt><dd>{currency(resource.data.receitas)}</dd></div>
            <div><dt>Despesas</dt><dd>{currency(resource.data.despesas)}</dd></div>
            <div><dt>Investimento líquido</dt><dd>{currency(resource.data.investimentoLiquido)}</dd></div>
            <div><dt>Saldo livre</dt><dd>{currency(resource.data.saldoLivre)}</dd></div>
          </dl>}
    </article>
  )
}

function DifferencePanel({ current, earlier }: {
  current: Resource<ResumoMensal>
  earlier: Resource<ResumoMensal>
}) {
  const selected = current.data
  const previous = earlier.data
  const confirmed = !current.loading && !earlier.loading && !current.error && !earlier.error
    && selected !== null && previous !== null
  const differences = confirmed && selected && previous ? comparisonFields.map(({ field, label: title }) => ({
    title,
    cents: differenceInCents(selected[field], previous[field]),
  })) : null

  return (
    <article className="panel report-difference">
      <header className="panel-header"><div><span className="panel-kicker">Comparativo</span><h2>Diferença absoluta</h2></div></header>
      <p className="report-difference-note">Competência selecionada − mês anterior. O sinal indica apenas a diferença, não uma recomendação ou avaliação de desempenho.</p>
      {current.loading || earlier.loading
        ? <p className="report-loading" role="status">Aguardando os dois resumos…</p>
        : !differences
          ? <p className="report-loading" role="status">Diferença indisponível. Confirme os dois resumos acima.</p>
          : differences.some(({ cents }) => cents === null)
            ? <p className="report-loading" role="status">Diferença indisponível: valores fora da precisão de centavos suportada.</p>
            : <dl className="report-metrics">{differences.map(({ title, cents }) => (
              <div key={title}><dt>{title}</dt><dd>{signedCurrency(cents!)}</dd></div>
            ))}</dl>}
    </article>
  )
}

function MonthlyReport({ token, year, month }: { token: string; year: number; month: number }) {
  const [exportError, setExportError] = useState<string | null>(null)
  const previous = new Date(year, month - 2, 1)
  const previousYear = previous.getFullYear()
  const previousMonth = previous.getMonth() + 1
  const current = useApiResource(useCallback(async () =>
    confirmSummary(await financeApi.resumo(token, year, month), year, month), [token, year, month]))
  const earlier = useApiResource(useCallback(async () =>
    confirmSummary(await financeApi.resumo(token, previousYear, previousMonth), previousYear, previousMonth),
  [token, previousYear, previousMonth]))
  const categories = useApiResource(useCallback(async () =>
    confirmCategories(await financeApi.gastosCategoria(token, year, month)), [token, year, month]))
  const canExport = !current.loading && !earlier.loading && !categories.loading
    && !current.error && !earlier.error && !categories.error
    && current.data !== null && earlier.data !== null && categories.data !== null
    && canExportMonthlyReport(current.data, earlier.data, categories.data)

  function downloadCsv() {
    if (!canExport || !current.data || !earlier.data || !categories.data) return
    setExportError(null)
    let url: string | null = null
    let link: HTMLAnchorElement | null = null
    try {
      const csv = buildMonthlyReportCsv(current.data, earlier.data, categories.data)
      const objectUrl = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
      url = objectUrl
      link = document.createElement('a')
      link.href = objectUrl
      link.download = `investmind-relatorio-${year}-${String(month).padStart(2, '0')}.csv`
      document.body.append(link)
      link.click()
      const revoke = URL.revokeObjectURL.bind(URL)
      window.setTimeout(() => revoke(objectUrl), 1000)
    } catch {
      if (url) {
        try { URL.revokeObjectURL(url) } catch { /* A aba libera o objeto ao encerrar. */ }
      }
      setExportError('Não foi possível preparar o CSV. Tente novamente.')
    } finally {
      link?.remove()
    }
  }

  return (
    <>
      <section className="report-overview" aria-label="Comparação entre competências">
        <SummaryPanel title="Competência selecionada" year={year} month={month} resource={current} />
        <SummaryPanel title="Mês anterior" year={previousYear} month={previousMonth} resource={earlier} />
      </section>
      <DifferencePanel current={current} earlier={earlier} />
      <article className="panel report-categories">
        <header className="panel-header">
          <div><span className="panel-kicker">Competência selecionada</span><h2>Despesas por categoria</h2></div>
        </header>
        {categories.loading ? <div className="report-loading" role="status">Carregando categorias…</div>
          : categories.error || !categories.data
            ? <ErrorState message={categories.error ?? 'Categorias indisponíveis.'} onRetry={categories.refresh} />
            : categories.data.length === 0
              ? <EmptyState icon="budget" title="Nenhuma despesa por categoria" description="Não há despesas categorizadas nesta competência." />
              : <ol className="report-category-list">
                {[...categories.data].sort((a, b) => b.valor - a.valor || a.categoria.localeCompare(b.categoria))
                  .map((item) => <li key={item.categoria}><span>{label(item.categoria)}</span><strong>{currency(item.valor)}</strong></li>)}
              </ol>}
      </article>
      <p className="report-disclaimer">Despesas incluem as parcelas de cartão na competência do vencimento, sem somar novamente o pagamento da fatura. Saldo livre = receitas − despesas − aportes + resgates. As consultas são independentes e podem refletir momentos diferentes se houver alterações durante a leitura.</p>
      <section className="panel report-download" aria-label="Exportar relatório">
        <h2>Baixar relatório</h2>
        <p>O CSV contém os dois resumos, as diferenças e todas as categorias exibidas. É gerado nesta aba, sem enviar dados a outro serviço. O arquivo contém informações financeiras: guarde-o em local privado.</p>
        <SecondaryButton icon="arrow-down" disabled={!canExport} onClick={downloadCsv}>Baixar CSV</SecondaryButton>
        {!canExport && <p role="status">O download fica disponível após confirmar todos os dados e a precisão dos valores.</p>}
        {exportError && <p role="alert">{exportError}</p>}
      </section>
    </>
  )
}

export function ReportsPage() {
  const { session } = useAuth()
  const [year, setYear] = useState(() => new Date().getFullYear())
  const [month, setMonth] = useState(() => new Date().getMonth() + 1)
  useDocumentTitle('Relatórios')

  return (
    <div className="page-stack reports-page">
      <PageHeader eyebrow="Análise financeira" title="Relatórios" description="Compare o mês selecionado ao anterior e confira todas as despesas por categoria." />
      <div className="toolbar-row"><MonthPicker year={year} month={month} onChange={(nextYear, nextMonth) => { setYear(nextYear); setMonth(nextMonth) }} /></div>
      {session?.token
        ? <MonthlyReport key={`${year}-${month}`} token={session.token} year={year} month={month} />
        : <ErrorState message="Sessão indisponível." />}
    </div>
  )
}
