import { useMemo, useRef, useState, type FormEvent } from 'react'
import {
  financeApi,
  type ContaFinanceira,
  type MercadoAtivoDetalhe,
  type MovimentacaoInvestimento,
} from '../../api/finance'
import { ApiError } from '../../api/http'
import { useAuth } from '../../auth/useAuth'
import { readableError } from '../../hooks/useApiResource'
import { currency, dateTime, label, nowInput } from '../../utils/format'
import { estimateInvestmentCents, formatInvestmentCents, formatInvestmentUnitPrice, projectInvestmentBalanceCents } from '../../utils/investmentAmount'
import { confirmedCreatedInvestment, confirmedInvestmentMovement } from '../../utils/investmentConfirmation'
import { Icon } from '../Icon'
import { FormError, Modal, PrimaryButton, SecondaryButton } from '../ui'

type OperationMode = 'COMPRA' | 'VENDA'
type FlowStep = 'DADOS' | 'REVISAO' | 'COMPROVANTE'

interface Receipt {
  positionId: number
  movement: MovimentacaoInvestimento | null
  accountName: string
  quantity: number
  price: number
  totalCents: number
  recordedAt: string
}

interface OperationRequest {
  positionId: number | null
  ticker: string
  assetType: MercadoAtivoDetalhe['tipoAtivo']
  accountName: string
  totalCents: number
  body: {
    tipo: OperationMode
    quantidade: number
    precoUnitario: number
    dataMovimentacao: string
    contaId: number
  }
}

const uncertainResponse = 'A API respondeu à gravação, mas não confirmou os dados do comprovante. O registro pode ter ocorrido. Confira a posição e o histórico antes de tentar outra operação; para repetir, mantenha os mesmos dados.'

function createIdempotencyKey() {
  if (typeof globalThis.crypto?.randomUUID === 'function') {
    return globalThis.crypto.randomUUID()
  }
  return `invest-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

function validOperationDate(value: string): boolean {
  const time = new Date(value).getTime()
  return Number.isFinite(time) && time <= Date.now()
}

export function InvestmentOperationFlow({
  asset,
  accounts,
  mode,
  onClose,
  onWriteStarted,
  onWriteRejected,
  unresolvedWrite,
  onAcknowledgedWrite,
  onCompleted,
  onUncertainWrite,
  updateStatus,
  onRetryUpdate,
}: {
  asset: MercadoAtivoDetalhe
  accounts: ContaFinanceira[]
  mode: OperationMode
  onClose: () => void
  onWriteStarted: () => void
  onWriteRejected: () => void
  unresolvedWrite: boolean
  onAcknowledgedWrite: () => void
  onCompleted: () => void
  onUncertainWrite: () => void
  updateStatus: 'loading' | 'error' | 'ready'
  onRetryUpdate: () => void
}) {
  const { session } = useAuth()
  const idempotencyKey = useRef(createIdempotencyKey())
  const requestRef = useRef<OperationRequest | null>(null)
  const submittingRef = useRef(false)
  const [step, setStep] = useState<FlowStep>('DADOS')
  const [quantity, setQuantity] = useState('')
  const [price, setPrice] = useState('')
  const [accountId, setAccountId] = useState(String(accounts[0]?.id ?? ''))
  const [operationDate, setOperationDate] = useState(nowInput())
  const [acknowledged, setAcknowledged] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [attempted, setAttempted] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [receipt, setReceipt] = useState<Receipt | null>(null)

  const quantityNumber = Number(quantity)
  const priceNumber = Number(price)
  const totalCents = estimateInvestmentCents(quantity, price)
  const selectedAccount = accounts.find((account) => account.ativa && account.id === Number(accountId))
  const projectedBalanceCents = selectedAccount && totalCents !== null
    ? projectInvestmentBalanceCents(selectedAccount.saldoAtual, totalCents, mode) : null
  const title = mode === 'COMPRA' ? `Registrar compra de ${asset.ticker}` : `Registrar venda de ${asset.ticker}`

  const steps = useMemo(() => [
    { value: 'DADOS', text: 'Dados' },
    { value: 'REVISAO', text: 'Revisão' },
    { value: 'COMPROVANTE', text: 'Comprovante' },
  ] as const, [])

  const validate = () => {
    if (!Number.isFinite(quantityNumber) || quantityNumber <= 0) {
      return 'Informe uma quantidade maior que zero.'
    }
    if (mode === 'VENDA' && quantityNumber > asset.quantidadeCarteira) {
      return 'A quantidade de venda é maior que a posição disponível.'
    }
    if (!Number.isFinite(priceNumber) || priceNumber <= 0) {
      return 'Informe um preço unitário maior que zero.'
    }
    if (totalCents === null) return 'O valor estimado precisa ser maior que zero e representável em centavos, com quantidade de até 8 casas e preço de até 4 casas decimais.'
    if (!selectedAccount) return 'Escolha uma conta financeira válida.'
    if (!operationDate || !validOperationDate(operationDate)) {
      return 'A data da operação deve ser válida e não pode estar no futuro.'
    }
    return null
  }

  const review = (event: FormEvent) => {
    event.preventDefault()
    const message = validate()
    if (message) {
      setError(message)
      return
    }
    setError(null)
    setStep('REVISAO')
  }

  const confirm = async () => {
    if (!session || submittingRef.current) return
    let request = requestRef.current
    if (!request) {
      if (unresolvedWrite) {
        setError('Confira a posição e o histórico antes de iniciar outra tentativa com uma nova chave.')
        return
      }
      const message = validate()
      if (message || totalCents === null || !selectedAccount) {
        setError(message ?? 'Não foi possível calcular o valor estimado da operação.')
        setStep('DADOS')
        return
      }
      if (!acknowledged) {
        setError('Confirme que esta operação é apenas um registro contábil.')
        return
      }
      request = {
        positionId: asset.investimentoId,
        ticker: asset.ticker,
        assetType: asset.tipoAtivo,
        accountName: selectedAccount.nome,
        totalCents,
        body: {
          tipo: mode,
          quantidade: quantityNumber,
          precoUnitario: priceNumber,
          dataMovimentacao: `${operationDate}:00`,
          contaId: selectedAccount.id,
        },
      }
      requestRef.current = request
      setAttempted(true)
    }

    submittingRef.current = true
    setSubmitting(true)
    setError(null)
    let requestSent = false
    let uncertainSignaled = false
    try {
      let positionId = request.positionId
      let movement: MovimentacaoInvestimento | null = null

      if (positionId != null) {
        requestSent = true
        onWriteStarted()
        const response: unknown = await financeApi.movimentarInvestimento(
          session.token,
          positionId,
          request.body,
          idempotencyKey.current,
        )
        if (!confirmedInvestmentMovement(response, request.body)) {
          uncertainSignaled = true
          onUncertainWrite()
          throw new Error(uncertainResponse)
        }
        movement = response
      } else {
        if (request.body.tipo === 'VENDA') throw new Error('Não existe posição disponível para venda.')
        requestSent = true
        onWriteStarted()
        const investment: unknown = await financeApi.criarInvestimento(session.token, {
          ticker: request.ticker,
          tipoAtivo: request.assetType,
          quantidade: request.body.quantidade,
          precoMedio: request.body.precoUnitario,
          dataCompra: request.body.dataMovimentacao.slice(0, 10),
          contaId: request.body.contaId,
        }, idempotencyKey.current)
        if (!confirmedCreatedInvestment(investment, request.ticker, request.assetType)) {
          uncertainSignaled = true
          onUncertainWrite()
          throw new Error(uncertainResponse)
        }
        positionId = investment.id
      }

      setReceipt({
        positionId,
        movement,
        accountName: movement?.contaNome ?? request.accountName,
        quantity: movement?.quantidade ?? request.body.quantidade,
        price: movement?.precoUnitario ?? request.body.precoUnitario,
        totalCents: movement ? Math.round(movement.valorTotal * 100) : request.totalCents,
        recordedAt: movement?.dataMovimentacao ?? request.body.dataMovimentacao,
      })
      setStep('COMPROVANTE')
      onCompleted()
    } catch (reason) {
      if (reason instanceof ApiError && (reason.status === 400 || reason.status === 422)) {
        requestRef.current = null
        idempotencyKey.current = createIdempotencyKey()
        setAttempted(false)
        onWriteRejected()
      } else if (requestSent && !uncertainSignaled) {
        onUncertainWrite()
      }
      setError(readableError(reason))
    } finally {
      submittingRef.current = false
      setSubmitting(false)
    }
  }

  return (
    <Modal
      title={step === 'COMPROVANTE' ? 'Comprovante de registro' : title}
      description="O InvestMind registra a movimentação para organização financeira; não envia ordens à bolsa."
      onClose={() => { if (!submittingRef.current) onClose() }}
      size="large"
    >
      <ol className="operation-steps" aria-label="Etapas da operação">
        {steps.map((item, index) => (
          <li key={item.value} className={step === item.value ? 'active' : steps.findIndex((candidate) => candidate.value === step) > index ? 'done' : ''}>
            <span>{steps.findIndex((candidate) => candidate.value === step) > index ? <Icon name="check" size={14} /> : index + 1}</span>
            {item.text}
          </li>
        ))}
      </ol>

      {step === 'DADOS' && (
        <form className="operation-form" onSubmit={review}>
          <FormError message={error} />
          <div className="operation-asset-summary">
            <span>{asset.ticker.slice(0, 2)}</span>
            <div><strong>{asset.ticker}</strong><small>{asset.nome ?? label(asset.tipoAtivo)}</small></div>
            <b>Cotação de referência: {asset.preco == null ? 'indisponível' : currency(asset.preco)}</b>
          </div>
          <div className="form-row">
            <label className="field">
              <span>Quantidade</span>
              <input
                autoFocus
                type="number"
                min="0.00000001"
                max={mode === 'VENDA' ? asset.quantidadeCarteira : undefined}
                step="0.00000001"
                value={quantity}
                onChange={(event) => setQuantity(event.target.value)}
                required
              />
              {mode === 'VENDA' && <small>Disponível: {asset.quantidadeCarteira.toLocaleString('pt-BR', { maximumFractionDigits: 8 })}</small>}
            </label>
            <label className="field">
              <span>Preço unitário informado</span>
              <div className="input-prefix"><span>R$</span><input type="number" min="0.0001" step="0.0001" value={price} onChange={(event) => setPrice(event.target.value)} required /></div>
              <small>Digite o preço (até 4 casas decimais, sem notação científica). A cotação não é um preço executado.</small>
            </label>
          </div>
          <p className="investment-source-note investment-form-note">Use quantidade de até 8 casas decimais, sem notação científica.</p>
          <div className="form-row">
            <label className="field">
              <span>Conta financeira</span>
              <select value={accountId} onChange={(event) => setAccountId(event.target.value)} required>
                <option value="">Selecione</option>
                {accounts.map((account) => <option key={account.id} value={account.id}>{account.nome} — {currency(account.saldoAtual)}</option>)}
              </select>
            </label>
            <label className="field">
              <span>Data e hora do registro</span>
              <input type="datetime-local" max={nowInput()} value={operationDate} onChange={(event) => setOperationDate(event.target.value)} required />
              <small>Use a data real da operação que deseja registrar.</small>
            </label>
          </div>
          <div className="operation-total-preview">
            <span>Valor total estimado</span>
            <strong>{totalCents === null ? '—' : formatInvestmentCents(totalCents)}</strong>
            {selectedAccount && projectedBalanceCents != null && <small>Saldo projetado em {selectedAccount.nome}: {formatInvestmentCents(projectedBalanceCents)}</small>}
            {projectedBalanceCents != null && projectedBalanceCents < 0 && <em><Icon name="warning" size={14} />A conta ficará negativa; o InvestMind permite esse registro e destacará o saldo.</em>}
          </div>
          <div className="form-actions"><SecondaryButton onClick={onClose}>Cancelar</SecondaryButton><PrimaryButton icon="arrow-right" type="submit">Revisar operação</PrimaryButton></div>
        </form>
      )}

      {step === 'REVISAO' && (
        <div className="operation-review">
          <FormError message={error} />
          {attempted && error && <div className="receipt-disclaimer"><Icon name="warning" size={15} />A tentativa anterior pode ter sido registrada. Repetir usa a mesma chave e os mesmos dados; confira o histórico antes de iniciar outra operação.</div>}
          {!attempted && unresolvedWrite && <div className="receipt-disclaimer manual-confirmation-warning" role="status"><Icon name="warning" size={15} /><span>Uma tentativa anterior pode ter sido registrada. Confira a posição e o histórico antes de enviar dados corrigidos com uma nova chave.</span><SecondaryButton disabled={updateStatus !== 'ready'} onClick={onAcknowledgedWrite}>Já conferi o histórico</SecondaryButton></div>}
          <div className="review-banner"><Icon name="shield" /><div><strong>Revise antes de confirmar</strong><span>Nenhuma negociação real será executada.</span></div></div>
          <dl>
            <div><dt>Operação</dt><dd>{mode === 'COMPRA' ? 'Compra a registrar' : 'Venda a registrar'}</dd></div>
            <div><dt>Ativo</dt><dd>{asset.ticker} · {asset.nome}</dd></div>
            <div><dt>Quantidade</dt><dd>{quantityNumber.toLocaleString('pt-BR', { maximumFractionDigits: 8 })}</dd></div>
            <div><dt>Preço unitário</dt><dd>{totalCents === null ? '—' : formatInvestmentUnitPrice(price)}</dd></div>
            <div><dt>Valor total estimado</dt><dd>{totalCents === null ? '—' : formatInvestmentCents(totalCents)}</dd></div>
            <div><dt>Conta</dt><dd>{selectedAccount?.nome}</dd></div>
            <div><dt>Data</dt><dd>{dateTime(`${operationDate}:00`)}</dd></div>
            <div><dt>Saldo projetado</dt><dd>{projectedBalanceCents === null ? '—' : formatInvestmentCents(projectedBalanceCents)}</dd></div>
          </dl>
          <label className="operation-consent"><input type="checkbox" checked={acknowledged} onChange={(event) => setAcknowledged(event.target.checked)} disabled={attempted} /><span>Confirmo que estou registrando uma operação já realizada ou uma simulação pessoal, sem envio de ordem à bolsa.</span></label>
          <div className="form-actions"><SecondaryButton icon="chevron-left" onClick={() => { setError(null); setStep('DADOS') }} disabled={submitting || attempted}>Voltar</SecondaryButton><PrimaryButton icon="check" onClick={() => void confirm()} disabled={submitting || (!attempted && unresolvedWrite)}>{submitting ? 'Registrando…' : 'Confirmar registro'}</PrimaryButton></div>
        </div>
      )}

      {step === 'COMPROVANTE' && receipt && (
        <div className="operation-receipt">
          <span className="receipt-check"><Icon name="check" size={28} /></span>
          <h3>Registro concluído</h3>
          <p>O registro foi confirmado pela API. A posição e a lista de operações são consultadas separadamente.</p>
          {updateStatus === 'loading' && <div className="receipt-update-status" role="status"><Icon name="warning" size={16} />Reconsultando a posição. Os valores da página ainda podem estar desatualizados.</div>}
          {updateStatus === 'error' && <div className="receipt-update-status" role="alert"><Icon name="warning" size={16} /><span>Não foi possível reconsultar a posição. O registro acima permanece confirmado, mas os dados da página podem estar desatualizados.</span><button type="button" onClick={onRetryUpdate}>Tentar atualizar a posição</button></div>}
          {updateStatus === 'ready' && <div className="receipt-update-status" role="status"><Icon name="check" size={16} />Consulta da posição concluída. A lista de operações é carregada separadamente.</div>}
          <div className="receipt-reference"><span>Referência interna</span><strong>{receipt.movement ? `MOV-${receipt.movement.id}` : `POS-${receipt.positionId}`}</strong></div>
          <dl>
            <div><dt>Ativo</dt><dd>{asset.ticker}</dd></div>
            <div><dt>Tipo</dt><dd>{mode === 'COMPRA' ? 'Compra' : 'Venda'}</dd></div>
            <div><dt>Quantidade</dt><dd>{receipt.quantity.toLocaleString('pt-BR', { maximumFractionDigits: 8 })}</dd></div>
            <div><dt>{receipt.movement ? 'Preço' : 'Preço informado'}</dt><dd>{formatInvestmentUnitPrice(String(receipt.price))}</dd></div>
            <div><dt>{receipt.movement ? 'Total' : 'Total estimado com os dados informados'}</dt><dd>{formatInvestmentCents(receipt.totalCents)}</dd></div>
            <div><dt>Conta</dt><dd>{receipt.accountName}</dd></div>
            <div><dt>{receipt.movement ? 'Registrado para' : 'Data informada'}</dt><dd>{dateTime(receipt.recordedAt)}</dd></div>
          </dl>
          <div className="receipt-disclaimer"><Icon name="warning" size={15} />Este comprovante confirma somente o registro no InvestMind. Ele não comprova execução, custódia ou liquidação em bolsa.</div>
          <PrimaryButton icon="check" onClick={onClose}>Concluir</PrimaryButton>
        </div>
      )}
    </Modal>
  )
}
