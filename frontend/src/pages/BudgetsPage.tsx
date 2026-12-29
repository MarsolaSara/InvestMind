import { useCallback, useState, type FormEvent } from 'react'
import { categoriasDespesa, financeApi, type CategoriaFinanceira, type Orcamento } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { Badge, EmptyState, ErrorState, FormError, IconButton, LoadingState, Modal, MonthPicker, PageHeader, PrimaryButton, SecondaryButton } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, label, percent } from '../utils/format'

export function BudgetsPage() {
  const { session } = useAuth()
  const now = new Date()
  const [year, setYear] = useState(now.getFullYear())
  const [month, setMonth] = useState(now.getMonth() + 1)
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<Orcamento | null>(null)
  const [category, setCategory] = useState<CategoriaFinanceira>('ALIMENTACAO')
  const [limit, setLimit] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  useDocumentTitle('Orçamentos')

  const loader = useCallback(() => {
    if (!session) throw new Error('Sessão indisponível')
    return financeApi.orcamentos(session.token, year, month)
  }, [month, session, year])
  const { data: budgets, loading, error, refresh } = useApiResource(loader)

  function open(budget?: Orcamento) {
    setEditing(budget ?? null)
    setCategory(budget?.categoria ?? categoriasDespesa.find((item) => !budgets?.some((value) => value.categoria === item)) ?? 'ALIMENTACAO')
    setLimit(budget ? String(budget.valorLimite) : '')
    setFormError(null)
    setModalOpen(true)
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    setSubmitting(true)
    setFormError(null)
    try {
      if (editing) await financeApi.atualizarOrcamento(session.token, editing.id, Number(limit))
      else await financeApi.criarOrcamento(session.token, { categoria: category, ano: year, mes: month, valorLimite: Number(limit) })
      setModalOpen(false)
      refresh()
    } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  async function remove(id: number) {
    if (!session) return
    try { await financeApi.excluirOrcamento(session.token, id); refresh() } catch (reason) { setFormError(readableError(reason)) }
  }

  const totalLimit = budgets?.reduce((sum, item) => sum + Number(item.valorLimite), 0) ?? 0
  const totalUsed = budgets?.reduce((sum, item) => sum + Number(item.valorConsumido), 0) ?? 0
  const available = totalLimit - totalUsed
  const usedPercent = totalLimit ? (totalUsed / totalLimit) * 100 : 0

  return (
    <div className="page-stack">
      <PageHeader eyebrow="Planejamento mensal" title="Orçamentos" description="Defina limites realistas e veja antes quando uma categoria sair da rota." action={<PrimaryButton onClick={() => open()}>Novo orçamento</PrimaryButton>} />
      <div className="toolbar-row"><MonthPicker year={year} month={month} onChange={(nextYear, nextMonth) => { setYear(nextYear); setMonth(nextMonth) }} /><span className="toolbar-hint"><Icon name="bell" size={16} /> Alertas automáticos em 80% e 100%</span></div>
      {formError && !modalOpen && <div className="soft-warning"><Icon name="warning" size={16} />{formError}<button type="button" onClick={() => setFormError(null)}>Fechar</button></div>}
      {loading && !budgets && <LoadingState />}
      {error && !budgets && <ErrorState message={error} onRetry={refresh} />}

      {budgets && <>
        <section className="budget-overview">
          <article className="budget-gauge-card"><div className="budget-gauge" style={{ '--progress': `${Math.min(usedPercent, 100) * 3.6}deg` } as React.CSSProperties}><span><strong>{percent(usedPercent)}</strong><small>utilizado</small></span></div><div><span>Planejado para o mês</span><strong>{currency(totalLimit)}</strong><p>{currency(totalUsed)} já consumidos</p></div></article>
          <article><span>Disponível</span><strong className={available < 0 ? 'negative' : 'positive'}>{currency(available)}</strong><small>em todas as categorias</small></article>
          <article><span>Categorias monitoradas</span><strong>{budgets.length}</strong><small>{budgets.filter((item) => item.status === 'EXCEDIDO').length} acima do limite</small></article>
        </section>

        {budgets.length === 0 ? <div className="panel"><EmptyState icon="budget" title="Planeje seu primeiro limite" description="Comece pelas categorias que mais pesam no mês, como moradia e alimentação." action={<PrimaryButton onClick={() => open()}>Criar orçamento</PrimaryButton>} /></div> : (
          <section className="budget-grid">{budgets.map((budget, index) => {
            const progress = Math.max(0, Math.min(Number(budget.percentualConsumido), 100))
            const tone = budget.status === 'EXCEDIDO' ? 'danger' : budget.status === 'ALERTA' ? 'warning' : 'success'
            return <article className="budget-card" key={budget.id}><header><span className={`budget-category budget-category--${(index % 6) + 1}`}><Icon name={budget.categoria === 'MORADIA' ? 'bank' : budget.categoria === 'TRANSPORTE' ? 'repeat' : budget.categoria === 'SAUDE' ? 'shield' : 'receipt'} /></span><div className="card-actions"><IconButton label="Editar limite" icon="edit" onClick={() => open(budget)} /><IconButton label="Excluir orçamento" icon="trash" danger onClick={() => void remove(budget.id)} /></div></header><div className="budget-card-title"><h2>{label(budget.categoria)}</h2><Badge tone={tone}>{label(budget.status)}</Badge></div><div className="budget-values"><div><span>Consumido</span><strong>{currency(budget.valorConsumido)}</strong></div><div><span>Limite</span><strong>{currency(budget.valorLimite)}</strong></div></div><span className={`budget-progress budget-progress--${tone}`}><i style={{ width: `${progress}%` }} /></span><footer><span>{percent(budget.percentualConsumido)} usado</span><strong className={budget.valorDisponivel < 0 ? 'negative' : ''}>{currency(budget.valorDisponivel)} {budget.valorDisponivel >= 0 ? 'livres' : 'acima'}</strong></footer></article>
          })}</section>
        )}
      </>}

      {modalOpen && <Modal title={editing ? 'Editar orçamento' : 'Novo orçamento'} description="O consumo combina despesas manuais e parcelas de cartão da competência." onClose={() => setModalOpen(false)} size="small"><form className="resource-form" onSubmit={submit}><FormError message={formError} /><label className="field"><span>Categoria</span><select value={category} disabled={Boolean(editing)} onChange={(event) => setCategory(event.target.value as CategoriaFinanceira)}>{categoriasDespesa.map((item) => <option key={item} value={item} disabled={!editing && budgets?.some((budget) => budget.categoria === item)}>{label(item)}</option>)}</select></label><label className="field"><span>Limite mensal</span><div className="input-prefix"><span>R$</span><input type="number" min="0.01" step="0.01" value={limit} onChange={(event) => setLimit(event.target.value)} placeholder="0,00" required autoFocus /></div></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setModalOpen(false)}>Cancelar</SecondaryButton><PrimaryButton type="submit" icon="check" disabled={submitting}>{submitting ? 'Salvando…' : 'Salvar orçamento'}</PrimaryButton></div></form></Modal>}
    </div>
  )
}
