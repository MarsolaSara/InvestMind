import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { categoriasDespesa, categoriasReceita, financeApi, type CategoriaFinanceira } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { Badge, EmptyState, ErrorState, FormError, IconButton, LoadingState, Modal, MonthPicker, PageHeader, PageNavigation, PrimaryButton, SecondaryButton, SegmentedControl } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, date, label, todayInput } from '../utils/format'

type Tab = 'lancamentos' | 'transferencias' | 'recorrencias'
type ModalType = 'lancamento' | 'transferencia' | 'recorrencia' | null
const PAGE_SIZE = 25

function TransactionsList({ token, year, month, page, hasAccounts, onPageChange, onAdd, onRemove }: {
  token: string
  year: number
  month: number
  page: number
  hasAccounts: boolean
  onPageChange: (page: number) => void
  onAdd: () => void
  onRemove: (id: number, lastOnFinalPage: boolean) => Promise<void>
}) {
  const loader = useCallback(() => financeApi.lancamentosPaginados(token, year, month, page, PAGE_SIZE),
    [token, year, month, page])
  const { data, loading, error, refresh } = useApiResource(loader)
  const [deletingId, setDeletingId] = useState<number | null>(null)

  useEffect(() => {
    // A última página pode ficar vazia após uma exclusão ou alteração concorrente.
    if (!loading && !error && data?.items.length === 0 && page > 0) onPageChange(page - 1)
  }, [data, error, loading, onPageChange, page])

  if (loading) return <LoadingState label="Carregando lançamentos…" />
  if (error || !data) return <ErrorState message={error ?? 'Lançamentos indisponíveis.'} onRetry={refresh} />
  if (data.items.length === 0 && page > 0) return <LoadingState label="Voltando à página anterior…" />

  return (
    <>
      {data.items.length === 0 ? (
        <EmptyState icon="receipt" title="Nenhum lançamento neste mês" description="Adicione sua primeira receita ou despesa para começar." action={<PrimaryButton onClick={onAdd} disabled={!hasAccounts}>Adicionar lançamento</PrimaryButton>} />
      ) : (
        <div className="responsive-table"><table><thead><tr><th>Descrição</th><th>Conta</th><th>Categoria</th><th>Data</th><th>Valor</th><th><span className="sr-only">Ações</span></th></tr></thead><tbody>{data.items.map((item) => {
          const income = item.tipo === 'RECEITA' || item.tipo === 'TRANSFERENCIA_ENTRADA' || item.tipo === 'RESGATE'
          return <tr key={item.id}><td><div className="table-leading"><span className={`transaction-symbol ${income ? 'income' : 'expense'}`}><Icon name={income ? 'arrow-down' : 'arrow-up'} size={15} /></span><div><strong>{item.descricao}</strong><small>{label(item.origem)}</small></div></div></td><td>{item.contaNome}</td><td><Badge>{label(item.categoria)}</Badge></td><td>{date(item.dataLancamento)}</td><td><strong className={income ? 'positive' : 'negative'}>{income ? '+' : '−'} {currency(item.valor)}</strong></td><td>{item.origem === 'MANUAL' && <IconButton label="Excluir lançamento" icon="trash" danger disabled={deletingId !== null} onClick={() => {
            setDeletingId(item.id)
            void onRemove(item.id, page > 0 && data.items.length === 1 && !data.temProxima).finally(() => setDeletingId(null))
          }} />}</td></tr>
        })}</tbody></table></div>
      )}
      <PageNavigation label="Páginas de lançamentos" page={page} hasNext={data.temProxima} onPageChange={onPageChange} />
    </>
  )
}

function TransfersList({ token, year, month, page, hasTwoAccounts, onPageChange, onAdd, onCancel }: {
  token: string
  year: number
  month: number
  page: number
  hasTwoAccounts: boolean
  onPageChange: (page: number) => void
  onAdd: () => void
  onCancel: (id: number, lastOnFinalPage: boolean) => Promise<void>
}) {
  const loader = useCallback(() => financeApi.transferenciasPaginadas(token, year, month, page, PAGE_SIZE),
    [token, year, month, page])
  const { data, loading, error, refresh } = useApiResource(loader)
  const [cancelingId, setCancelingId] = useState<number | null>(null)

  useEffect(() => {
    if (!loading && !error && data?.items.length === 0 && page > 0) onPageChange(page - 1)
  }, [data, error, loading, onPageChange, page])

  if (loading) return <LoadingState label="Carregando transferências…" />
  if (error || !data) return <ErrorState message={error ?? 'Transferências indisponíveis.'} onRetry={refresh} />
  if (data.items.length === 0 && page > 0) return <LoadingState label="Voltando à página anterior…" />

  return (
    <>
      {data.items.length === 0 ? (
        <EmptyState icon="repeat" title="Nenhuma transferência no mês" description="Movimente valores entre suas contas mantendo os dois lados conciliados." action={<PrimaryButton icon="repeat" onClick={onAdd} disabled={!hasTwoAccounts}>Fazer transferência</PrimaryButton>} />
      ) : (
        <div className="responsive-table"><table><thead><tr><th>Origem</th><th>Destino</th><th>Descrição</th><th>Data</th><th>Valor</th><th>Status</th><th /></tr></thead><tbody>{data.items.map((item) => <tr key={item.id}><td><strong>{item.contaOrigemNome}</strong></td><td><strong>{item.contaDestinoNome}</strong></td><td>{item.descricao || 'Transferência entre contas'}</td><td>{date(item.dataTransferencia)}</td><td><strong>{currency(item.valor)}</strong></td><td><Badge tone={item.status === 'EFETIVADA' ? 'success' : 'neutral'}>{label(item.status)}</Badge></td><td>{item.status === 'EFETIVADA' && <IconButton label="Estornar transferência" icon="trash" danger disabled={cancelingId !== null} onClick={() => {
          setCancelingId(item.id)
          void onCancel(item.id, page > 0 && data.items.length === 1 && !data.temProxima).finally(() => setCancelingId(null))
        }} />}</td></tr>)}</tbody></table></div>
      )}
      <PageNavigation label="Páginas de transferências" page={page} hasNext={data.temProxima} onPageChange={onPageChange} />
    </>
  )
}

export function TransactionsPage() {
  const { session } = useAuth()
  const current = new Date()
  const [year, setYear] = useState(current.getFullYear())
  const [month, setMonth] = useState(current.getMonth() + 1)
  const [page, setPage] = useState(0)
  const [ledgerRevision, setLedgerRevision] = useState(0)
  const [transferPage, setTransferPage] = useState(0)
  const [transferRevision, setTransferRevision] = useState(0)
  const [tab, setTab] = useState<Tab>('lancamentos')
  const [modal, setModal] = useState<ModalType>(null)
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [type, setType] = useState<'RECEITA' | 'DESPESA'>('DESPESA')
  const [accountId, setAccountId] = useState('')
  const [destinationId, setDestinationId] = useState('')
  const [category, setCategory] = useState<CategoriaFinanceira>('ALIMENTACAO')
  const [description, setDescription] = useState('')
  const [value, setValue] = useState('')
  const [transactionDate, setTransactionDate] = useState(todayInput())
  const [dayOfMonth, setDayOfMonth] = useState(String(new Date().getDate()))
  const [endDate, setEndDate] = useState('')
  useDocumentTitle('Movimentações')

  const loader = useCallback(async () => {
    if (!session) throw new Error('Sessão indisponível')
    const [accounts, summary, recurrences] = await Promise.all([
      financeApi.contas(session.token),
      financeApi.resumo(session.token, year, month),
      financeApi.recorrencias(session.token),
    ])
    return { accounts, summary, recurrences, year, month }
  }, [month, session, year])
  const { data, loading, error, refresh } = useApiResource(loader)
  const baseData = !loading && !error && data?.year === year && data?.month === month ? data : null

  const categories = type === 'RECEITA' ? categoriasReceita : categoriasDespesa

  function changeType(next: 'RECEITA' | 'DESPESA') {
    setType(next)
    setCategory(next === 'RECEITA' ? 'SALARIO' : 'ALIMENTACAO')
  }

  function open(next: Exclude<ModalType, null>) {
    setModal(next)
    setFormError(null)
    setType('DESPESA')
    setCategory('ALIMENTACAO')
    setDescription('')
    setValue('')
    setTransactionDate(todayInput())
    setEndDate('')
    setAccountId(baseData?.accounts[0] ? String(baseData.accounts[0].id) : '')
    setDestinationId(baseData?.accounts[1] ? String(baseData.accounts[1].id) : '')
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    setSubmitting(true)
    setFormError(null)
    try {
      if (modal === 'lancamento') {
        await financeApi.criarLancamento(session.token, {
          contaId: Number(accountId), tipo: type, categoria: category,
          descricao: description.trim(), valor: Number(value), dataLancamento: transactionDate,
        })
      } else if (modal === 'transferencia') {
        await financeApi.criarTransferencia(session.token, {
          contaOrigemId: Number(accountId), contaDestinoId: Number(destinationId),
          valor: Number(value), descricao: description.trim() || undefined,
          dataTransferencia: transactionDate,
        })
      } else if (modal === 'recorrencia') {
        await financeApi.criarRecorrencia(session.token, {
          contaId: Number(accountId), tipo: type, categoria: category,
          descricao: description.trim(), valor: Number(value), diaDoMes: Number(dayOfMonth),
          dataInicio: transactionDate, dataFim: endDate || undefined,
        })
      }
      setModal(null)
      if (modal === 'transferencia') {
        setTransferPage(0)
        setTransferRevision((revision) => revision + 1)
      }
      setPage(0)
      setLedgerRevision((revision) => revision + 1)
      refresh()
    } catch (reason) {
      setFormError(readableError(reason))
    } finally {
      setSubmitting(false)
    }
  }

  async function remove(kind: Tab, id: number, lastOnFinalPage = false) {
    if (!session) return
    try {
      if (kind === 'lancamentos') await financeApi.excluirLancamento(session.token, id)
      if (kind === 'transferencias') await financeApi.cancelarTransferencia(session.token, id)
      if (kind === 'recorrencias') await financeApi.desativarRecorrencia(session.token, id)
      if (kind === 'lancamentos' && lastOnFinalPage) setPage((previous) => Math.max(0, previous - 1))
      if (kind === 'transferencias') {
        if (lastOnFinalPage) setTransferPage((previous) => Math.max(0, previous - 1))
        setTransferRevision((revision) => revision + 1)
      }
      setLedgerRevision((revision) => revision + 1)
      refresh()
    } catch (reason) {
      setFormError(readableError(reason))
    }
  }

  const hasAccounts = Boolean(baseData?.accounts.length)

  return (
    <div className="page-stack">
      <PageHeader eyebrow="Fluxo financeiro" title="Movimentações" description="Registre entradas, saídas e transferências sem perder o histórico." action={<div className="split-actions"><SecondaryButton icon="repeat" onClick={() => open('transferencia')} disabled={!hasAccounts}>Transferir</SecondaryButton><PrimaryButton onClick={() => open('lancamento')} disabled={!hasAccounts}>Novo lançamento</PrimaryButton></div>} />

      <div className="toolbar-row"><MonthPicker year={year} month={month} onChange={(nextYear, nextMonth) => { setYear(nextYear); setMonth(nextMonth); setPage(0); setTransferPage(0) }} /><SegmentedControl label="Tipo de movimentação" value={tab} onChange={setTab} options={[{ value: 'lancamentos', label: 'Lançamentos' }, { value: 'transferencias', label: 'Transferências' }, { value: 'recorrencias', label: 'Recorrências' }]} /></div>

      {(loading || (!error && !baseData)) && <LoadingState />}
      {error && <ErrorState message={error} onRetry={refresh} />}
      {baseData && (
        <>
          <section className="finance-summary-grid">
            <article><span className="summary-icon income"><Icon name="arrow-down" /></span><div><span>Receitas</span><strong>{currency(baseData.summary.receitas)}</strong></div></article>
            <article><span className="summary-icon expense"><Icon name="arrow-up" /></span><div><span>Despesas</span><strong>{currency(baseData.summary.despesas)}</strong></div></article>
            <article><span className="summary-icon investment"><Icon name="investments" /></span><div><span>Investimento líquido</span><strong>{currency(baseData.summary.investimentoLiquido)}</strong></div></article>
            <article className="featured"><span>Saldo livre</span><strong className={baseData.summary.saldoLivre < 0 ? 'negative' : ''}>{currency(baseData.summary.saldoLivre)}</strong><small>Receitas − despesas − aportes + resgates</small></article>
          </section>

          {formError && !modal && <div className="soft-warning"><Icon name="warning" size={16} />{formError}<button type="button" onClick={() => setFormError(null)}>Fechar</button></div>}

          <section className="panel data-panel">
            <header className="panel-header"><div><span className="panel-kicker">{tab === 'recorrencias' ? 'Automação' : 'Competência selecionada'}</span><h2>{tab === 'lancamentos' ? 'Lançamentos do mês' : tab === 'transferencias' ? 'Transferências do mês' : 'Lançamentos recorrentes'}</h2></div>{tab === 'recorrencias' && <PrimaryButton onClick={() => open('recorrencia')} disabled={!hasAccounts}>Nova recorrência</PrimaryButton>}</header>

            {tab === 'lancamentos' && session && <TransactionsList key={`${year}-${month}-${page}-${ledgerRevision}-${session.token}`} token={session.token} year={year} month={month} page={page} hasAccounts={hasAccounts} onPageChange={setPage} onAdd={() => open('lancamento')} onRemove={(id, lastOnFinalPage) => remove('lancamentos', id, lastOnFinalPage)} />}

            {tab === 'transferencias' && session && <TransfersList key={`${year}-${month}-${transferPage}-${transferRevision}-${session.token}`} token={session.token} year={year} month={month} page={transferPage} hasTwoAccounts={baseData.accounts.length >= 2} onPageChange={setTransferPage} onAdd={() => open('transferencia')} onCancel={(id, lastOnFinalPage) => remove('transferencias', id, lastOnFinalPage)} />}

            {tab === 'recorrencias' && (baseData.recurrences.length === 0 ? <EmptyState icon="repeat" title="Nada recorrente por enquanto" description="Automatize salário, aluguel, assinaturas e outros lançamentos mensais." action={<PrimaryButton onClick={() => open('recorrencia')} disabled={!hasAccounts}>Criar recorrência</PrimaryButton>} /> : <div className="resource-list">{baseData.recurrences.map((item) => <article className="resource-row" key={item.id}><span className={`resource-icon ${item.tipo === 'RECEITA' ? 'income' : 'expense'}`}><Icon name="repeat" /></span><div className="resource-main"><strong>{item.descricao}</strong><span>{item.contaNome} · Todo dia {item.diaDoMes}</span></div><div className="resource-meta"><strong className={item.tipo === 'RECEITA' ? 'positive' : ''}>{item.tipo === 'RECEITA' ? '+' : '−'} {currency(item.valor)}</strong><span>Próximo: {date(item.proximaDataGeracao)}</span></div><Badge tone={item.ativa ? 'success' : 'neutral'}>{item.ativa ? 'Ativa' : 'Inativa'}</Badge>{item.ativa && <IconButton label="Desativar recorrência" icon="trash" danger onClick={() => void remove('recorrencias', item.id)} />}</article>)}</div>)}
          </section>
        </>
      )}

      {modal && (
        <Modal title={modal === 'lancamento' ? 'Novo lançamento' : modal === 'transferencia' ? 'Transferir entre contas' : 'Nova recorrência'} description={modal === 'transferencia' ? 'A saída e a entrada serão registradas de forma atômica.' : 'Preencha os dados para manter seu fluxo atualizado.'} onClose={() => setModal(null)}>
          <form className="resource-form" onSubmit={submit}>
            <FormError message={formError} />
            {modal !== 'transferencia' && <SegmentedControl label="Tipo do lançamento" className="type-selector" value={type} onChange={changeType} options={[{ value: 'DESPESA', label: <><Icon name="arrow-up" size={17} />Despesa</>, className: 'expense' }, { value: 'RECEITA', label: <><Icon name="arrow-down" size={17} />Receita</>, className: 'income' }]} />}
            {modal === 'transferencia' ? <div className="form-row"><label className="field"><span>Conta de origem</span><select value={accountId} onChange={(event) => setAccountId(event.target.value)} required><option value="">Selecione</option>{baseData?.accounts.map((account) => <option key={account.id} value={account.id}>{account.nome} — {currency(account.saldoAtual)}</option>)}</select></label><label className="field"><span>Conta de destino</span><select value={destinationId} onChange={(event) => setDestinationId(event.target.value)} required><option value="">Selecione</option>{baseData?.accounts.filter((account) => String(account.id) !== accountId).map((account) => <option key={account.id} value={account.id}>{account.nome}</option>)}</select></label></div> : <label className="field"><span>Conta</span><select value={accountId} onChange={(event) => setAccountId(event.target.value)} required><option value="">Selecione uma conta</option>{baseData?.accounts.map((account) => <option key={account.id} value={account.id}>{account.nome} — {currency(account.saldoAtual)}</option>)}</select></label>}
            {modal !== 'transferencia' && <label className="field"><span>Categoria</span><select value={category} onChange={(event) => setCategory(event.target.value as CategoriaFinanceira)}>{categories.map((item) => <option key={item} value={item}>{label(item)}</option>)}</select></label>}
            <label className="field"><span>Descrição</span><input value={description} onChange={(event) => setDescription(event.target.value)} placeholder={modal === 'transferencia' ? 'Opcional' : 'Ex.: Supermercado da semana'} maxLength={200} required={modal !== 'transferencia'} /></label>
            <div className="form-row"><label className="field"><span>Valor</span><div className="input-prefix"><span>R$</span><input type="number" min="0.01" step="0.01" value={value} onChange={(event) => setValue(event.target.value)} required /></div></label><label className="field"><span>{modal === 'recorrencia' ? 'Data inicial' : 'Data'}</span><input type="date" value={transactionDate} onChange={(event) => setTransactionDate(event.target.value)} required /></label></div>
            {modal === 'recorrencia' && <div className="form-row"><label className="field"><span>Dia de geração</span><input type="number" min="1" max="31" value={dayOfMonth} onChange={(event) => setDayOfMonth(event.target.value)} required /></label><label className="field"><span>Data final <small>(opcional)</small></span><input type="date" min={transactionDate} value={endDate} onChange={(event) => setEndDate(event.target.value)} /></label></div>}
            <div className="form-actions"><SecondaryButton type="button" onClick={() => setModal(null)}>Cancelar</SecondaryButton><PrimaryButton type="submit" icon="check" disabled={submitting}>{submitting ? 'Salvando…' : modal === 'transferencia' ? 'Confirmar transferência' : 'Salvar'}</PrimaryButton></div>
          </form>
        </Modal>
      )}
    </div>
  )
}
