import { useCallback, useState, type FormEvent } from 'react'
import { financeApi, type MetaFinanceira } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { Badge, EmptyState, ErrorState, FormError, IconButton, LoadingState, Modal, PageHeader, PrimaryButton, SecondaryButton } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, date, percent, todayInput } from '../utils/format'

function futureDate() {
  const date = new Date()
  date.setFullYear(date.getFullYear() + 1)
  return date.toISOString().slice(0, 10)
}

export function GoalsPage() {
  const { session } = useAuth()
  const [modal, setModal] = useState<'create' | 'update' | null>(null)
  const [selected, setSelected] = useState<MetaFinanceira | null>(null)
  const [form, setForm] = useState({ nome: '', alvo: '', atual: '0', data: futureDate() })
  const [newValue, setNewValue] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  useDocumentTitle('Metas')

  const loader = useCallback(() => {
    if (!session) throw new Error('Sessão indisponível')
    return financeApi.metas(session.token)
  }, [session])
  const { data: goals, loading, error, refresh } = useApiResource(loader)

  function openCreate() {
    setForm({ nome: '', alvo: '', atual: '0', data: futureDate() })
    setFormError(null)
    setModal('create')
  }

  function openUpdate(goal: MetaFinanceira) {
    setSelected(goal)
    setNewValue(String(goal.valorAtual))
    setFormError(null)
    setModal('update')
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    setSubmitting(true)
    setFormError(null)
    try {
      if (modal === 'create') await financeApi.criarMeta(session.token, {
        nome: form.nome.trim(), valorAlvo: Number(form.alvo), valorAtual: Number(form.atual), dataLimite: form.data,
      })
      if (modal === 'update' && selected) await financeApi.atualizarValorMeta(session.token, selected.id, Number(newValue))
      setModal(null)
      refresh()
    } catch (reason) { setFormError(readableError(reason)) } finally { setSubmitting(false) }
  }

  async function remove(id: number) {
    if (!session) return
    try { await financeApi.excluirMeta(session.token, id); refresh() } catch (reason) { setFormError(readableError(reason)) }
  }

  const active = goals?.filter((goal) => !goal.concluida) ?? []
  const completed = goals?.filter((goal) => goal.concluida) ?? []
  const totalTarget = active.reduce((sum, goal) => sum + Number(goal.valorAlvo), 0)
  const totalSaved = active.reduce((sum, goal) => sum + Number(goal.valorAtual), 0)

  return (
    <div className="page-stack">
      <PageHeader eyebrow="Planos que saem do papel" title="Metas financeiras" description="Dê nome aos seus objetivos e acompanhe cada avanço até chegar lá." action={<PrimaryButton onClick={openCreate}>Criar meta</PrimaryButton>} />
      {formError && !modal && <div className="soft-warning"><Icon name="warning" size={16} />{formError}<button type="button" onClick={() => setFormError(null)}>Fechar</button></div>}
      {loading && !goals && <LoadingState />}
      {error && !goals && <ErrorState message={error} onRetry={refresh} />}
      {goals && <>
        <section className="goal-overview"><article className="goal-overview-main"><span className="goal-overview-icon"><Icon name="target" /></span><div><span>Progresso dos objetivos ativos</span><strong>{currency(totalSaved)} <small>de {currency(totalTarget)}</small></strong><span className="goal-track goal-track--large"><i style={{ width: `${totalTarget ? Math.min((totalSaved / totalTarget) * 100, 100) : 0}%` }} /></span></div></article><article><span>Em andamento</span><strong>{active.length}</strong><small>objetivos ativos</small></article><article><span>Concluídas</span><strong>{completed.length}</strong><small>conquistas alcançadas</small></article></section>
        {goals.length === 0 ? <div className="panel"><EmptyState icon="target" title="Qual é o seu próximo objetivo?" description="Reserva de emergência, viagem ou entrada de um imóvel: transforme o plano em progresso." action={<PrimaryButton onClick={openCreate}>Criar primeira meta</PrimaryButton>} /></div> : <section className="goals-grid">{goals.map((goal, index) => <article className={`goal-card goal-card--${(index % 4) + 1}`} key={goal.id}><header><span className="goal-icon"><Icon name={goal.concluida ? 'check' : 'target'} /></span><div className="card-actions"><IconButton label="Atualizar valor" icon="edit" onClick={() => openUpdate(goal)} /><IconButton label="Excluir meta" icon="trash" danger onClick={() => void remove(goal.id)} /></div></header><div className="goal-card-title"><h2>{goal.nome}</h2>{goal.concluida && <Badge tone="success">Concluída</Badge>}</div><div className="goal-amount"><strong>{currency(goal.valorAtual)}</strong><span>de {currency(goal.valorAlvo)}</span></div><span className="goal-track goal-track--large"><i style={{ width: `${Math.min(goal.percentualConcluido, 100)}%` }} /></span><div className="goal-percent"><strong>{percent(goal.percentualConcluido)}</strong><span>{currency(goal.valorRestante)} restantes</span></div><footer><div><Icon name="calendar" size={15} /><span>Até {date(goal.dataLimite)}</span></div>{!goal.concluida && <div><Icon name="sparkles" size={15} /><span>{currency(goal.valorMensalNecessario)}/mês</span></div>}</footer><button type="button" className="goal-update" onClick={() => openUpdate(goal)}>{goal.concluida ? 'Ajustar valor' : 'Atualizar progresso'}<Icon name="arrow-right" size={16} /></button></article>)}</section>}
      </>}

      {modal === 'create' && <Modal title="Nova meta" description="Escolha um valor e um prazo que façam sentido para sua realidade." onClose={() => setModal(null)}><form className="resource-form" onSubmit={submit}><FormError message={formError} /><label className="field"><span>Nome do objetivo</span><input value={form.nome} onChange={(event) => setForm({ ...form, nome: event.target.value })} placeholder="Ex.: Reserva de emergência" required autoFocus /></label><div className="form-row"><label className="field"><span>Valor alvo</span><div className="input-prefix"><span>R$</span><input type="number" min="0.01" step="0.01" value={form.alvo} onChange={(event) => setForm({ ...form, alvo: event.target.value })} required /></div></label><label className="field"><span>Quanto já possui</span><div className="input-prefix"><span>R$</span><input type="number" min="0" step="0.01" value={form.atual} onChange={(event) => setForm({ ...form, atual: event.target.value })} required /></div></label></div><label className="field"><span>Data limite</span><input type="date" min={todayInput()} value={form.data} onChange={(event) => setForm({ ...form, data: event.target.value })} required /></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setModal(null)}>Cancelar</SecondaryButton><PrimaryButton type="submit" disabled={submitting}>{submitting ? 'Criando…' : 'Criar meta'}</PrimaryButton></div></form></Modal>}

      {modal === 'update' && selected && <Modal title="Atualizar progresso" description={selected.nome} onClose={() => setModal(null)} size="small"><form className="resource-form" onSubmit={submit}><FormError message={formError} /><div className="current-goal-value"><span>Valor atual registrado</span><strong>{currency(selected.valorAtual)}</strong></div><label className="field"><span>Novo valor acumulado</span><div className="input-prefix"><span>R$</span><input type="number" min="0" step="0.01" max={selected.valorAlvo} value={newValue} onChange={(event) => setNewValue(event.target.value)} required autoFocus /></div><small>Informe o total que você já acumulou, não apenas o último aporte.</small></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setModal(null)}>Cancelar</SecondaryButton><PrimaryButton type="submit" icon="check" disabled={submitting}>{submitting ? 'Atualizando…' : 'Salvar progresso'}</PrimaryButton></div></form></Modal>}
    </div>
  )
}
