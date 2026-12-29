import type { GastoCategoria, ResumoMensal } from '../api/finance'
import { label } from './format'

export const comparisonFields = [
  { field: 'receitas', label: 'Receitas' },
  { field: 'despesas', label: 'Despesas' },
  { field: 'investimentoLiquido', label: 'Investimento líquido' },
  { field: 'saldoLivre', label: 'Saldo livre' },
] as const

export function toSafeCents(value: number): number | null {
  const cents = Math.round(value * 100)
  return Number.isSafeInteger(cents) && value === cents / 100 ? cents : null
}

export function differenceInCents(current: number, previous: number): number | null {
  const currentCents = toSafeCents(current)
  const previousCents = toSafeCents(previous)
  if (currentCents === null || previousCents === null) return null
  const difference = currentCents - previousCents
  return Number.isSafeInteger(difference) ? difference : null
}

export function canExportMonthlyReport(
  selected: ResumoMensal,
  previous: ResumoMensal,
  categories: GastoCategoria[],
) {
  return comparisonFields.every(({ field }) =>
    toSafeCents(selected[field]) !== null && toSafeCents(previous[field]) !== null
      && differenceInCents(selected[field], previous[field]) !== null)
    && categories.every((item) => toSafeCents(item.valor) !== null)
}

function csvText(value: string) {
  // Planilhas podem executar fórmulas mesmo em campos CSV entre aspas.
  // eslint-disable-next-line no-control-regex
  const clean = value.replace(/[\u0000-\u001f\u007f-\u009f\u200b-\u200d\ufeff]/g, ' ').trim()
  const neutralized = /^[=+\-@]/.test(clean) ? `'${clean}` : clean
  return `"${neutralized.replace(/"/g, '""')}"`
}

function csvAmount(cents: number) {
  const sign = cents < 0 ? '-' : ''
  const absolute = Math.abs(cents)
  return `${sign}${Math.floor(absolute / 100)},${String(absolute % 100).padStart(2, '0')}`
}

function period({ ano, mes }: ResumoMensal) {
  return `${ano}-${String(mes).padStart(2, '0')}`
}

export function buildMonthlyReportCsv(
  selected: ResumoMensal,
  previous: ResumoMensal,
  categories: GastoCategoria[],
) {
  if (!canExportMonthlyReport(selected, previous, categories)) {
    throw new Error('O relatório não pode ser exportado com a precisão disponível.')
  }

  const rows = ['competencia;secao;indicador;valor_brl']
  const addRow = (date: string, section: string, indicator: string, cents: number) => {
    rows.push(`${csvText(date)};${csvText(section)};${csvText(indicator)};${csvAmount(cents)}`)
  }

  for (const summary of [selected, previous]) {
    for (const { field, label: title } of comparisonFields) {
      addRow(period(summary), 'resumo', title, toSafeCents(summary[field])!)
    }
  }
  for (const { field, label: title } of comparisonFields) {
    addRow(period(selected), 'diferenca_absoluta', title,
      differenceInCents(selected[field], previous[field])!)
  }
  for (const item of [...categories].sort((a, b) => b.valor - a.valor || a.categoria.localeCompare(b.categoria))) {
    addRow(period(selected), 'categoria', label(item.categoria), toSafeCents(item.valor)!)
  }

  return `\ufeff${rows.join('\r\n')}\r\n`
}
