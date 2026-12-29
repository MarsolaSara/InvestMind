import { useCallback, useState, type FormEvent } from 'react'
import { financeApi, type ContaFinanceira, type TipoConta } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { EmptyState, ErrorState, FormError, IconButton, LoadingState, Modal, PageHeader, PrimaryButton, SecondaryButton } from '../components/ui'
import { useToast } from '../components/useToast'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, date, label, todayInput } from '../utils/format'

const initialForm = {
  nome: '',
  tipo: 'CORRENTE' as TipoConta,
  instituicao: '',
  saldoInicial: '0',
  dataSaldoInicial: todayInput(),
  incluirPatrimonio: true,
}

export function AccountsPage() {
  const { session } = useAuth()
  const { pushToast } = useToast()
  const [formOpen, setFormOpen] = useState(false)
  const [editing, setEditing] = useState<ContaFinanceira | null>(null)
  const [removing, setRemoving] = useState<ContaFinanceira | null>(null)
  const [form, setForm] = useState(initialForm)
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  useDocumentTitle('Contas')

  const loader = useCallback(() => {
    if (!session) throw new Error('Sessão indisponível')
    return financeApi.contas(session.token)
  }, [session])
  const { data: accounts, loading, error, refresh } = useApiResource(loader)

  function openCreate() {
    setEditing(null)
    setForm(initialForm)
    setFormError(null)
    setFormOpen(true)
  }

  function openEdit(account: ContaFinanceira) {
    setEditing(account)
    setForm({
      nome: account.nome,
      tipo: account.tipo,
      instituicao: account.instituicao ?? '',
      saldoInicial: String(account.saldoInicial),
      dataSaldoInicial: account.dataSaldoInicial,
      incluirPatrimonio: account.incluirPatrimonio,
    })
    setFormError(null)
    setFormOpen(true)
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    setSubmitting(true)
    setFormError(null)
    try {
      if (editing) {
        await financeApi.atualizarConta(session.token, editing.id, {
          nome: form.nome.trim(),
          tipo: form.tipo,
          instituicao: form.instituicao.trim() || undefined,
          incluirPatrimonio: form.incluirPatrimonio,
        })
      } else {
        await financeApi.criarConta(session.token, {
          nome: form.nome.trim(),
          tipo: form.tipo,
          instituicao: form.instituicao.trim() || undefined,
          saldoInicial: Number(form.saldoInicial),
          dataSaldoInicial: form.dataSaldoInicial,
          incluirPatrimonio: form.incluirPatrimonio,
        })
      }
      setFormOpen(false)
      pushToast({
        title: editing ? 'Conta atualizada' : 'Conta adicionada',
        description: `${form.nome.trim()} está pronta para uso.`,
        tone: 'success',
      })
      refresh()
    } catch (reason) {
      setFormError(readableError(reason))
    } finally {
      setSubmitting(false)
    }
  }

  async function deactivate() {
    if (!session || !removing) return
    setSubmitting(true)
    setFormError(null)
    try {
      await financeApi.desativarConta(session.token, removing.id)
      pushToast({
        title: 'Conta desativada',
        description: `${removing.nome} não aparecerá em novas operações.`,
        tone: 'success',
      })
      setRemoving(null)
      refresh()
    } catch (reason) {
      setFormError(readableError(reason))
    } finally {
      setSubmitting(false)
    }
  }

  const total = accounts?.reduce((sum, account) => sum + Number(account.saldoAtual), 0) ?? 0
  const included = accounts?.filter((account) => account.incluirPatrimonio).length ?? 0

  return (
    <div className="page-stack">
      <PageHeader
        eyebrow="Seu caixa"
        title="Contas e saldos"
        description="Centralize onde seu dinheiro está e mantenha o patrimônio sempre atualizado."
        action={<PrimaryButton onClick={openCreate}>Adicionar conta</PrimaryButton>}
      />

      <section className="summary-strip">
        <div><span>Saldo total</span><strong className={total < 0 ? 'negative' : ''}>{currency(total)}</strong></div>
        <div><span>Contas ativas</span><strong>{accounts?.length ?? 0}</strong></div>
        <div><span>No patrimônio</span><strong>{included}</strong></div>
        <div className="summary-strip-note"><Icon name="shield" size={18} /><span>Os saldos são calculados pelo histórico de lançamentos, sem sobrescrever movimentações.</span></div>
      </section>

      {loading && !accounts && <LoadingState />}
      {error && !accounts && <ErrorState message={error} onRetry={refresh} />}
      {accounts?.length === 0 && (
        <div className="panel"><EmptyState icon="bank" title="Adicione sua primeira conta" description="Conta corrente, poupança ou dinheiro em espécie: organize tudo em um só lugar." action={<PrimaryButton onClick={openCreate}>Criar conta</PrimaryButton>} /></div>
      )}

      {!!accounts?.length && (
        <section className="account-cards-grid">
          {accounts.map((account, index) => (
            <article className={`account-card account-card--${(index % 4) + 1}`} key={account.id}>
              <header>
                <span className="account-card-icon"><Icon name={account.tipo === 'CAIXA' ? 'wallet' : 'bank'} /></span>
                <div className="card-actions"><IconButton label="Editar conta" icon="edit" onClick={() => openEdit(account)} /><IconButton label="Desativar conta" icon="trash" danger onClick={() => { setFormError(null); setRemoving(account) }} /></div>
              </header>
              <div className="account-card-copy"><span>{account.instituicao || label(account.tipo)}</span><h2>{account.nome}</h2></div>
              <div className="account-card-balance"><span>Saldo disponível</span><strong className={account.saldoAtual < 0 ? 'negative' : ''}>{currency(account.saldoAtual)}</strong></div>
              <footer><span>{label(account.tipo)}</span><span>{account.incluirPatrimonio ? 'Incluída no patrimônio' : 'Fora do patrimônio'}</span></footer>
            </article>
          ))}
        </section>
      )}

      {!!accounts?.length && (
        <section className="panel data-panel">
          <header className="panel-header"><div><span className="panel-kicker">Detalhes</span><h2>Todas as contas</h2></div></header>
          <div className="responsive-table">
            <table><thead><tr><th>Conta</th><th>Tipo</th><th>Saldo inicial</th><th>Saldo atual</th><th>Desde</th><th><span className="sr-only">Ações</span></th></tr></thead>
              <tbody>{accounts.map((account) => <tr key={account.id}><td><strong>{account.nome}</strong><small>{account.instituicao || 'Sem instituição'}</small></td><td>{label(account.tipo)}</td><td>{currency(account.saldoInicial)}</td><td><strong className={account.saldoAtual < 0 ? 'negative' : 'positive'}>{currency(account.saldoAtual)}</strong></td><td>{date(account.dataSaldoInicial)}</td><td><div className="row-actions"><IconButton label="Editar" icon="edit" onClick={() => openEdit(account)} /></div></td></tr>)}</tbody>
            </table>
          </div>
        </section>
      )}

      {formOpen && (
        <Modal title={editing ? 'Editar conta' : 'Nova conta'} description={editing ? 'Ajuste os dados de identificação da conta.' : 'Informe o saldo de partida para começar com o valor correto.'} onClose={() => setFormOpen(false)}>
          <form className="resource-form" onSubmit={submit}>
            <FormError message={formError} />
            <label className="field"><span>Nome da conta</span><input value={form.nome} onChange={(event) => setForm({ ...form, nome: event.target.value })} placeholder="Ex.: Conta principal" maxLength={100} required autoFocus /></label>
            <div className="form-row">
              <label className="field"><span>Tipo</span><select value={form.tipo} onChange={(event) => setForm({ ...form, tipo: event.target.value as TipoConta })}><option value="CORRENTE">Conta corrente</option><option value="POUPANCA">Poupança</option><option value="CAIXA">Dinheiro / caixa</option></select></label>
              <label className="field"><span>Instituição</span><input value={form.instituicao} onChange={(event) => setForm({ ...form, instituicao: event.target.value })} placeholder="Ex.: Banco Inter" maxLength={100} /></label>
            </div>
            {!editing && <div className="form-row"><label className="field"><span>Saldo inicial</span><div className="input-prefix"><span>R$</span><input type="number" step="0.01" value={form.saldoInicial} onChange={(event) => setForm({ ...form, saldoInicial: event.target.value })} required /></div></label><label className="field"><span>Data do saldo</span><input type="date" max={todayInput()} value={form.dataSaldoInicial} onChange={(event) => setForm({ ...form, dataSaldoInicial: event.target.value })} required /></label></div>}
            <label className="toggle-field"><input type="checkbox" checked={form.incluirPatrimonio} onChange={(event) => setForm({ ...form, incluirPatrimonio: event.target.checked })} /><span className="toggle" /><span><strong>Incluir no patrimônio</strong><small>O saldo desta conta participa da visão consolidada.</small></span></label>
            <div className="form-actions"><SecondaryButton type="button" onClick={() => setFormOpen(false)}>Cancelar</SecondaryButton><PrimaryButton type="submit" icon={editing ? 'check' : 'plus'} disabled={submitting}>{submitting ? 'Salvando…' : editing ? 'Salvar alterações' : 'Criar conta'}</PrimaryButton></div>
          </form>
        </Modal>
      )}

      {removing && (
        <Modal title="Desativar conta?" description="A conta deixará de aparecer nas operações futuras." onClose={() => setRemoving(null)} size="small">
          <div className="confirm-content"><span className="confirm-icon"><Icon name="warning" /></span><p><strong>{removing.nome}</strong> possui saldo atual de <strong>{currency(removing.saldoAtual)}</strong>.</p><p>Por segurança, só é possível desativar uma conta com saldo zerado.</p><FormError message={formError} /><div className="form-actions"><SecondaryButton onClick={() => setRemoving(null)}>Voltar</SecondaryButton><PrimaryButton className="button button--danger" icon="trash" onClick={deactivate} disabled={submitting}>{submitting ? 'Desativando…' : 'Desativar conta'}</PrimaryButton></div></div>
        </Modal>
      )}
    </div>
  )
}
