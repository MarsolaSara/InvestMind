import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { categoriasDespesa, financeApi, type Cartao, type CategoriaFinanceira, type Fatura, type FaturasEmAbertoResumo } from '../api/finance'
import { useAuth } from '../auth/useAuth'
import { Icon } from '../components/Icon'
import { Badge, EmptyState, ErrorState, FormError, IconButton, LoadingState, Modal, PageHeader, PageNavigation, PrimaryButton, SecondaryButton, SegmentedControl } from '../components/ui'
import { readableError, useApiResource } from '../hooks/useApiResource'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { currency, date, label, todayInput } from '../utils/format'

type ModalKind = 'card' | 'purchase' | 'payment' | null
const PAGE_SIZE = 25

function validSummary(value: FaturasEmAbertoResumo | null): value is FaturasEmAbertoResumo {
  return value != null && typeof value === 'object'
    && Number.isSafeInteger(value.quantidade) && value.quantidade >= 0
    && typeof value.valorTotal === 'number' && Number.isFinite(value.valorTotal) && value.valorTotal >= 0
}

function RecentPurchases({ token, page, onPageChange, onCancel }: {
  token: string
  page: number
  onPageChange: (page: number) => void
  onCancel: (id: number) => void
}) {
  const loader = useCallback(() => financeApi.comprasCartaoPaginadas(token, page, PAGE_SIZE), [page, token])
  const { data, loading, error, refresh } = useApiResource(loader)

  useEffect(() => {
    if (!loading && !error && data?.items.length === 0 && page > 0) onPageChange(page - 1)
  }, [data, error, loading, onPageChange, page])

  if (loading) return <LoadingState label="Carregando compras…" />
  if (error || !data) return <ErrorState message={error ?? 'Compras indisponíveis.'} onRetry={refresh} />
  if (data.items.length === 0 && page > 0) return <LoadingState label="Voltando à página anterior de compras…" />

  return <section className="panel data-panel"><header className="panel-header"><div><span className="panel-kicker">Histórico</span><h2>Compras recentes</h2></div></header>{data.items.length === 0 ? <EmptyState icon="receipt" title="Nenhuma compra registrada" description="As compras aparecerão aqui quando forem registradas." /> : <div className="responsive-table"><table><thead><tr><th>Compra</th><th>Cartão</th><th>Data</th><th>Parcelamento</th><th>Valor</th><th /></tr></thead><tbody>{data.items.map((purchase) => <tr key={purchase.id}><td><strong>{purchase.descricao}</strong><small>{label(purchase.categoria)}</small></td><td>{purchase.cartaoNome}</td><td>{date(purchase.dataCompra)}</td><td>{purchase.quantidadeParcelas}x de {currency(purchase.valorTotal / purchase.quantidadeParcelas)}</td><td><strong>{currency(purchase.valorTotal)}</strong></td><td><IconButton label="Cancelar compra" icon="trash" danger onClick={() => onCancel(purchase.id)} /></td></tr>)}</tbody></table></div>}<PageNavigation label="Páginas de compras" page={page} hasNext={data.temProxima} onPageChange={onPageChange} /></section>
}

function InvoicesList({ token, page, onPageChange, canPay, onPay }: {
  token: string
  page: number
  onPageChange: (page: number) => void
  canPay: boolean
  onPay: (invoice: Fatura) => void
}) {
  const loader = useCallback(() => financeApi.faturasPaginadas(token, page, PAGE_SIZE), [page, token])
  const { data, loading, error, refresh } = useApiResource(loader)

  useEffect(() => {
    if (!loading && !error && data?.items.length === 0 && page > 0) onPageChange(page - 1)
  }, [data, error, loading, onPageChange, page])

  if (loading) return <LoadingState label="Carregando faturas…" />
  if (error || !data) return <ErrorState message={error ?? 'Faturas indisponíveis.'} onRetry={refresh} />
  if (data.items.length === 0 && page > 0) return <LoadingState label="Voltando à página anterior…" />

  return (
    <>
      <section className="invoice-grid">
        {data.items.length === 0 ? <div className="panel full-span"><EmptyState icon="receipt" title="Nenhuma fatura gerada" description="As faturas aparecerão automaticamente quando uma compra for registrada." /></div> : data.items.map((invoice) => <article className="invoice-card" key={invoice.id}><header><div><span>{invoice.cartaoNome}</span><h2>{new Intl.DateTimeFormat('pt-BR', { month: 'long', year: 'numeric' }).format(new Date(invoice.ano, invoice.mes - 1))}</h2></div><Badge tone={invoice.status === 'PAGA' ? 'success' : invoice.status === 'FECHADA' ? 'warning' : 'info'}>{label(invoice.status)}</Badge></header><div className="invoice-total"><span>Valor da fatura</span><strong>{currency(invoice.valorTotal)}</strong></div><div className="invoice-dates"><div><span>Fecha em</span><strong>{date(invoice.dataFechamento)}</strong></div><div><span>Vence em</span><strong>{date(invoice.dataVencimento)}</strong></div></div><div className="invoice-installments"><span>{invoice.parcelas.length} {invoice.parcelas.length === 1 ? 'parcela' : 'parcelas'} nesta fatura</span>{invoice.parcelas.slice(0, 3).map((installment) => <div key={installment.id}><span>Parcela {installment.numeroParcela}/{installment.totalParcelas}</span><strong>{currency(installment.valor)}</strong></div>)}</div>{invoice.status !== 'PAGA' && <PrimaryButton icon="check" onClick={() => onPay(invoice)} disabled={!canPay || invoice.valorTotal <= 0}>Pagar fatura</PrimaryButton>}</article>)}
      </section>
      <PageNavigation label="Páginas de faturas" page={page} hasNext={data.temProxima} onPageChange={onPageChange} className="invoice-pagination" />
    </>
  )
}

export function CardsPage() {
  const { session } = useAuth()
  const [tab, setTab] = useState<'cards' | 'invoices'>('cards')
  const [modal, setModal] = useState<ModalKind>(null)
  const [editing, setEditing] = useState<Cartao | null>(null)
  const [selectedInvoice, setSelectedInvoice] = useState<Fatura | null>(null)
  const [invoicePage, setInvoicePage] = useState(0)
  const [invoiceRevision, setInvoiceRevision] = useState(0)
  const [purchasePage, setPurchasePage] = useState(0)
  const [purchaseRevision, setPurchaseRevision] = useState(0)
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [cardForm, setCardForm] = useState({ nome: '', instituicao: '', finalCartao: '', limite: '', fechamento: '5', vencimento: '12', contaId: '', incluirPatrimonio: true })
  const [purchaseForm, setPurchaseForm] = useState({ cartaoId: '', descricao: '', categoria: 'ALIMENTACAO' as CategoriaFinanceira, valor: '', data: todayInput(), parcelas: '1' })
  const [paymentForm, setPaymentForm] = useState({ contaId: '', data: todayInput() })
  useDocumentTitle('Cartões')

  const token = session?.token
  const loader = useCallback(async () => {
    if (!session) throw new Error('Sessão indisponível')
    const [cards, accounts] = await Promise.all([
      financeApi.cartoes(session.token), financeApi.contas(session.token),
    ])
    return { cards, accounts }
  }, [session])
  const { data: loadedData, loading, error, refresh } = useApiResource(loader)
  const data = !loading && !error ? loadedData : null
  const invoiceSummary = useApiResource(useCallback(() => token
    ? financeApi.faturasResumo(token) : Promise.reject(new Error('Sessão indisponível')), [token]))
  const summary = !invoiceSummary.loading && !invoiceSummary.error && validSummary(invoiceSummary.data)
    ? invoiceSummary.data : null

  function refreshFinancialData() {
    refresh()
    invoiceSummary.refresh()
    setInvoiceRevision((revision) => revision + 1)
    setPurchaseRevision((revision) => revision + 1)
  }

  function openCard(card?: Cartao) {
    setEditing(card ?? null)
    setFormError(null)
    setCardForm(card ? {
      nome: card.nome, instituicao: card.instituicao ?? '', finalCartao: card.finalCartao ?? '',
      limite: String(card.limiteTotal), fechamento: String(card.diaFechamento), vencimento: String(card.diaVencimento),
      contaId: card.contaPagamentoPadraoId ? String(card.contaPagamentoPadraoId) : '', incluirPatrimonio: card.incluirPatrimonio,
    } : { nome: '', instituicao: '', finalCartao: '', limite: '', fechamento: '5', vencimento: '12', contaId: data?.accounts[0] ? String(data.accounts[0].id) : '', incluirPatrimonio: true })
    setModal('card')
  }

  function openPurchase(cardId?: number) {
    setFormError(null)
    setPurchaseForm({ cartaoId: String(cardId ?? data?.cards[0]?.id ?? ''), descricao: '', categoria: 'ALIMENTACAO', valor: '', data: todayInput(), parcelas: '1' })
    setModal('purchase')
  }

  function openPayment(invoice: Fatura) {
    const card = data?.cards.find((item) => item.id === invoice.cartaoId)
    setSelectedInvoice(invoice)
    setPaymentForm({ contaId: String(card?.contaPagamentoPadraoId ?? data?.accounts[0]?.id ?? ''), data: todayInput() })
    setFormError(null)
    setModal('payment')
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!session) return
    setSubmitting(true)
    setFormError(null)
    try {
      if (modal === 'card') {
        const payload = {
          nome: cardForm.nome.trim(), instituicao: cardForm.instituicao.trim() || undefined,
          finalCartao: cardForm.finalCartao || undefined, limiteTotal: Number(cardForm.limite),
          diaFechamento: Number(cardForm.fechamento), diaVencimento: Number(cardForm.vencimento),
          contaPagamentoPadraoId: cardForm.contaId ? Number(cardForm.contaId) : undefined,
          incluirPatrimonio: cardForm.incluirPatrimonio,
        }
        if (editing) await financeApi.atualizarCartao(session.token, editing.id, payload)
        else await financeApi.criarCartao(session.token, payload)
      }
      if (modal === 'purchase') {
        await financeApi.criarCompraCartao(session.token, {
          cartaoId: Number(purchaseForm.cartaoId), descricao: purchaseForm.descricao.trim(),
          categoria: purchaseForm.categoria, valorTotal: Number(purchaseForm.valor),
          dataCompra: purchaseForm.data, quantidadeParcelas: Number(purchaseForm.parcelas),
        })
      }
      if (modal === 'payment' && selectedInvoice) {
        await financeApi.pagarFatura(session.token, selectedInvoice.id, {
          contaId: paymentForm.contaId ? Number(paymentForm.contaId) : undefined,
          dataPagamento: paymentForm.data,
        })
      }
      setModal(null)
      if (modal === 'purchase') {
        setInvoicePage(0)
        setPurchasePage(0)
      }
      refreshFinancialData()
    } catch (reason) {
      setFormError(readableError(reason))
    } finally {
      setSubmitting(false)
    }
  }

  async function removeCard(id: number) {
    if (!session) return
    try { await financeApi.desativarCartao(session.token, id); refreshFinancialData() } catch (reason) { setFormError(readableError(reason)) }
  }

  async function removePurchase(id: number) {
    if (!session) return
    try { await financeApi.cancelarCompraCartao(session.token, id); refreshFinancialData() } catch (reason) { setFormError(readableError(reason)) }
  }

  return (
    <div className="page-stack">
      <PageHeader eyebrow="Crédito sob controle" title="Cartões e faturas" description="Acompanhe limite, compras parceladas e vencimentos sem surpresas." action={<div className="split-actions"><SecondaryButton icon="receipt" onClick={() => openPurchase()} disabled={!data?.cards.length}>Nova compra</SecondaryButton><PrimaryButton onClick={() => openCard()}>Adicionar cartão</PrimaryButton></div>} />
      <div className="toolbar-row"><SegmentedControl label="Visualização de cartões" value={tab} onChange={setTab} options={[{ value: 'cards', label: 'Meus cartões' }, { value: 'invoices', label: 'Faturas', count: summary?.quantidade }]} /><div className="toolbar-summary"><span>Em aberto</span><strong>{summary ? currency(summary.valorTotal) : invoiceSummary.loading ? 'Carregando…' : 'Indisponível'}</strong>{!summary && !invoiceSummary.loading && <button className="toolbar-summary-retry" type="button" onClick={invoiceSummary.refresh}>Tentar novamente</button>}</div></div>
      {formError && !modal && <div className="soft-warning"><Icon name="warning" size={16} />{formError}<button type="button" onClick={() => setFormError(null)}>Fechar</button></div>}
      {loading && !data && <LoadingState />}
      {error && !data && <ErrorState message={error} onRetry={refresh} />}

      {data && tab === 'cards' && (
        <>
          {data.cards.length === 0 ? <div className="panel"><EmptyState icon="card" title="Nenhum cartão ativo" description="Cadastre um cartão para acompanhar novas compras, parcelas e faturas." action={<PrimaryButton onClick={() => openCard()}>Adicionar cartão</PrimaryButton>} /></div> : (
            <section className="credit-card-grid">{data.cards.map((card, index) => {
              const used = card.limiteTotal ? Math.min((card.limiteUtilizado / card.limiteTotal) * 100, 100) : 0
              return <article className={`credit-card credit-card--${(index % 3) + 1}`} key={card.id}><header><span className="credit-card-chip" /><span><Icon name="card" size={25} /></span></header><div className="credit-card-number">•••• •••• •••• {card.finalCartao || '0000'}</div><div className="credit-card-details"><div><span>Cartão</span><strong>{card.nome}</strong></div><div><span>Vencimento</span><strong>Dia {card.diaVencimento}</strong></div></div><div className="credit-card-limit"><div><span>Limite disponível</span><strong>{currency(card.limiteDisponivel)}</strong></div><span><i style={{ width: `${used}%` }} /></span><small>{currency(card.limiteUtilizado)} usados de {currency(card.limiteTotal)}</small></div><div className="credit-card-actions"><button type="button" onClick={() => openPurchase(card.id)}><Icon name="plus" size={16} />Compra</button><button type="button" onClick={() => openCard(card)}><Icon name="edit" size={16} />Editar</button><button type="button" aria-label="Desativar cartão" onClick={() => void removeCard(card.id)}><Icon name="trash" size={16} /></button></div></article>
            })}</section>
          )}
        </>
      )}

      {tab === 'cards' && token && <RecentPurchases key={`${purchasePage}-${purchaseRevision}-${token}`} token={token} page={purchasePage} onPageChange={setPurchasePage} onCancel={(id) => void removePurchase(id)} />}

      {tab === 'invoices' && token && <InvoicesList key={`${invoicePage}-${invoiceRevision}-${token}`} token={token} page={invoicePage} onPageChange={setInvoicePage} canPay={Boolean(data?.accounts.length)} onPay={openPayment} />}

      {modal === 'card' && <Modal title={editing ? 'Editar cartão' : 'Novo cartão'} description="Use apenas os quatro últimos dígitos. Nunca armazenamos o número completo." onClose={() => setModal(null)}><form className="resource-form" onSubmit={submit}><FormError message={formError} /><div className="form-row"><label className="field"><span>Nome do cartão</span><input value={cardForm.nome} onChange={(event) => setCardForm({ ...cardForm, nome: event.target.value })} placeholder="Ex.: Cartão principal" required autoFocus /></label><label className="field"><span>Instituição</span><input value={cardForm.instituicao} onChange={(event) => setCardForm({ ...cardForm, instituicao: event.target.value })} placeholder="Ex.: Nubank" /></label></div><div className="form-row"><label className="field"><span>Final do cartão</span><input inputMode="numeric" pattern="\d{4}" maxLength={4} value={cardForm.finalCartao} onChange={(event) => setCardForm({ ...cardForm, finalCartao: event.target.value.replace(/\D/g, '') })} placeholder="1234" /></label><label className="field"><span>Limite total</span><div className="input-prefix"><span>R$</span><input type="number" min="0.01" step="0.01" value={cardForm.limite} onChange={(event) => setCardForm({ ...cardForm, limite: event.target.value })} required /></div></label></div><div className="form-row"><label className="field"><span>Dia de fechamento</span><input type="number" min="1" max="28" value={cardForm.fechamento} onChange={(event) => setCardForm({ ...cardForm, fechamento: event.target.value })} required /></label><label className="field"><span>Dia de vencimento</span><input type="number" min="1" max="28" value={cardForm.vencimento} onChange={(event) => setCardForm({ ...cardForm, vencimento: event.target.value })} required /></label></div><label className="field"><span>Conta para pagamento</span><select value={cardForm.contaId} onChange={(event) => setCardForm({ ...cardForm, contaId: event.target.value })}><option value="">Escolher ao pagar</option>{data?.accounts.map((account) => <option key={account.id} value={account.id}>{account.nome}</option>)}</select></label><label className="toggle-field"><input type="checkbox" checked={cardForm.incluirPatrimonio} onChange={(event) => setCardForm({ ...cardForm, incluirPatrimonio: event.target.checked })} /><span className="toggle" /><span><strong>Incluir faturas no patrimônio</strong><small>Parcelas pendentes serão descontadas do patrimônio global.</small></span></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setModal(null)}>Cancelar</SecondaryButton><PrimaryButton type="submit" icon="check" disabled={submitting}>{submitting ? 'Salvando…' : 'Salvar cartão'}</PrimaryButton></div></form></Modal>}

      {modal === 'purchase' && <Modal title="Registrar compra" description="O InvestMind distribuirá as parcelas nas faturas corretas." onClose={() => setModal(null)}><form className="resource-form" onSubmit={submit}><FormError message={formError} /><label className="field"><span>Cartão</span><select value={purchaseForm.cartaoId} onChange={(event) => setPurchaseForm({ ...purchaseForm, cartaoId: event.target.value })} required>{data?.cards.map((card) => <option key={card.id} value={card.id}>{card.nome} — {currency(card.limiteDisponivel)} disponíveis</option>)}</select></label><label className="field"><span>Descrição</span><input value={purchaseForm.descricao} onChange={(event) => setPurchaseForm({ ...purchaseForm, descricao: event.target.value })} placeholder="Ex.: Notebook" required autoFocus /></label><label className="field"><span>Categoria</span><select value={purchaseForm.categoria} onChange={(event) => setPurchaseForm({ ...purchaseForm, categoria: event.target.value as CategoriaFinanceira })}>{categoriasDespesa.map((item) => <option value={item} key={item}>{label(item)}</option>)}</select></label><div className="form-row"><label className="field"><span>Valor total</span><div className="input-prefix"><span>R$</span><input type="number" min="0.01" step="0.01" value={purchaseForm.valor} onChange={(event) => setPurchaseForm({ ...purchaseForm, valor: event.target.value })} required /></div></label><label className="field"><span>Parcelas</span><input type="number" min="1" max="48" value={purchaseForm.parcelas} onChange={(event) => setPurchaseForm({ ...purchaseForm, parcelas: event.target.value })} required /></label></div><label className="field"><span>Data da compra</span><input type="date" value={purchaseForm.data} onChange={(event) => setPurchaseForm({ ...purchaseForm, data: event.target.value })} required /></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setModal(null)}>Cancelar</SecondaryButton><PrimaryButton type="submit" disabled={submitting}>{submitting ? 'Registrando…' : 'Registrar compra'}</PrimaryButton></div></form></Modal>}

      {modal === 'payment' && selectedInvoice && <Modal title="Pagar fatura" description={`Valor: ${currency(selectedInvoice.valorTotal)}`} onClose={() => setModal(null)} size="small"><form className="resource-form" onSubmit={submit}><FormError message={formError} /><label className="field"><span>Conta de pagamento</span><select value={paymentForm.contaId} onChange={(event) => setPaymentForm({ ...paymentForm, contaId: event.target.value })} required><option value="">Selecione</option>{data?.accounts.map((account) => <option value={account.id} key={account.id}>{account.nome} — {currency(account.saldoAtual)}</option>)}</select></label><label className="field"><span>Data do pagamento</span><input type="date" value={paymentForm.data} onChange={(event) => setPaymentForm({ ...paymentForm, data: event.target.value })} required /></label><div className="form-actions"><SecondaryButton type="button" onClick={() => setModal(null)}>Cancelar</SecondaryButton><PrimaryButton type="submit" icon="check" disabled={submitting}>{submitting ? 'Pagando…' : 'Confirmar pagamento'}</PrimaryButton></div></form></Modal>}
    </div>
  )
}
