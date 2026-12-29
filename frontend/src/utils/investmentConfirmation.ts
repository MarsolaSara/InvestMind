import type { MovimentacaoInvestimento, TipoAtivo } from '../api/finance'
import { estimateInvestmentCents } from './investmentAmount'
import { validInvestmentMovement } from './investmentMovements'

type ExpectedMovement = Pick<MovimentacaoInvestimento, 'tipo' | 'quantidade' | 'precoUnitario' | 'contaId'>

export function confirmedInvestmentMovement(
  value: unknown,
  expected: ExpectedMovement,
): value is MovimentacaoInvestimento {
  if (!validInvestmentMovement(value)) return false
  const cents = Math.round(value.valorTotal * 100)
  const expectedCents = estimateInvestmentCents(String(expected.quantidade), String(expected.precoUnitario))
  return value.tipo === expected.tipo
    && value.quantidade === expected.quantidade
    && value.precoUnitario === expected.precoUnitario
    && value.contaId === expected.contaId
    && expectedCents !== null && cents === expectedCents
    && Number.isSafeInteger(cents) && cents > 0 && value.valorTotal === cents / 100
}

export function confirmedCreatedInvestment(
  value: unknown,
  ticker: string,
  type: TipoAtivo,
): value is { id: number } {
  if (!value || typeof value !== 'object') return false
  const investment = value as { id?: unknown; ticker?: unknown; tipoAtivo?: unknown }
  return Number.isSafeInteger(investment.id) && (investment.id as number) > 0
    && investment.ticker === ticker && investment.tipoAtivo === type
}
