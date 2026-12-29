import type { MovimentacaoInvestimento } from '../api/finance'

export function validInvestmentMovement(value: unknown): value is MovimentacaoInvestimento {
  if (!value || typeof value !== 'object') return false
  const movement = value as Partial<MovimentacaoInvestimento>
  return Number.isSafeInteger(movement.id) && movement.id! > 0
    && (movement.tipo === 'COMPRA' || movement.tipo === 'VENDA')
    && typeof movement.quantidade === 'number' && Number.isFinite(movement.quantidade) && movement.quantidade > 0
    && typeof movement.precoUnitario === 'number' && Number.isFinite(movement.precoUnitario) && movement.precoUnitario > 0
    && typeof movement.valorTotal === 'number' && Number.isFinite(movement.valorTotal) && movement.valorTotal >= 0
    && (movement.lucroRealizado == null || (typeof movement.lucroRealizado === 'number' && Number.isFinite(movement.lucroRealizado)))
    && typeof movement.dataMovimentacao === 'string'
    && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/.test(movement.dataMovimentacao)
    && !Number.isNaN(Date.parse(movement.dataMovimentacao))
    && Number.isSafeInteger(movement.contaId) && movement.contaId! > 0
    && typeof movement.contaNome === 'string' && movement.contaNome.trim().length > 0
}
