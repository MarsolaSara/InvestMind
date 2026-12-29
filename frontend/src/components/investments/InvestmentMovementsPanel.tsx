import { useCallback, useEffect, useState } from 'react'
import { financeApi } from '../../api/finance'
import { useApiResource } from '../../hooks/useApiResource'
import { currency, dateTime } from '../../utils/format'
import { validInvestmentMovement } from '../../utils/investmentMovements'
import { Icon } from '../Icon'
import { EmptyState, ErrorState, LoadingState, PageNavigation } from '../ui'

const PAGE_SIZE = 8

function MovementList({ token, investmentId, page, onPageChange }: {
  token: string
  investmentId: number
  page: number
  onPageChange: (page: number) => void
}) {
  const loader = useCallback(async () => {
    const result = await financeApi.movimentacoesInvestimentoPaginadas(token, investmentId, page, PAGE_SIZE)
    if (!result.items.every(validInvestmentMovement)) {
      throw new Error('A API não confirmou os registros desta página. Tente novamente.')
    }
    return result
  }, [token, investmentId, page])
  const { data, loading, error, refresh } = useApiResource(loader)

  useEffect(() => {
    if (!loading && !error && data?.items.length === 0 && page > 0) onPageChange(page - 1)
  }, [data, error, loading, onPageChange, page])

  if (loading) return <LoadingState label="Carregando operações do ativo…" />
  if (error || !data) return <ErrorState message={error ?? 'Operações indisponíveis.'} onRetry={refresh} />
  if (data.items.length === 0 && page > 0) return <LoadingState label="Voltando à página anterior…" />

  return <>
    {data.items.length === 0 ? (
      <EmptyState icon="receipt" title="Nenhuma operação registrada" description="Quando você confirmar uma compra, ela aparecerá aqui com os dados informados." />
    ) : (
      <div className="asset-movement-list">
        {data.items.map((movement) => <div key={movement.id}>
          <span className={movement.tipo === 'COMPRA' ? 'movement-kind buy' : 'movement-kind sell'}><Icon name={movement.tipo === 'COMPRA' ? 'arrow-up' : 'arrow-down'} size={14} /></span>
          <div><strong>{movement.tipo === 'COMPRA' ? 'Compra registrada' : 'Venda registrada'}</strong><small>{dateTime(movement.dataMovimentacao)} · {movement.contaNome}</small></div>
          <span>{movement.quantidade.toLocaleString('pt-BR', { maximumFractionDigits: 8 })} × {currency(movement.precoUnitario)}</span>
          <b>{currency(movement.valorTotal)}</b>
        </div>)}
      </div>
    )}
    <PageNavigation label="Páginas de operações do ativo" page={page} hasNext={data.temProxima} onPageChange={onPageChange} />
  </>
}

export function InvestmentMovementsPanel({ token, investmentId }: { token: string; investmentId: number }) {
  const [page, setPage] = useState(0)
  return <MovementList key={page} token={token} investmentId={investmentId} page={page} onPageChange={setPage} />
}
