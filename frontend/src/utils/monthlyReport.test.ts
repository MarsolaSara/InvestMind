import { expect, it } from 'vitest'
import type { GastoCategoria, ResumoMensal } from '../api/finance'
import { buildMonthlyReportCsv, canExportMonthlyReport, differenceInCents } from './monthlyReport'

// Valores sintéticos usados só para verificar o conteúdo do CSV.
const selected: ResumoMensal = {
  ano: 2026, mes: 1, receitas: 200, despesas: 250, aportes: 20, resgates: 5,
  investimentoLiquido: 15, saldoLivre: -65,
}
const previous: ResumoMensal = {
  ano: 2025, mes: 12, receitas: 300, despesas: 250, aportes: 20, resgates: 5,
  investimentoLiquido: 15, saldoLivre: 35,
}

it('exporta meses, quatro agregados, diferenças e todas as categorias, sem alterar a fonte', () => {
  const categories: GastoCategoria[] = [
    { categoria: 'LAZER', valor: 5 }, { categoria: 'MORADIA', valor: 100 },
    { categoria: 'ALIMENTACAO', valor: 40 },
  ]
  const csv = buildMonthlyReportCsv(selected, previous, categories)
  const lines = csv.slice(1).trimEnd().split('\r\n')

  expect(csv.charCodeAt(0)).toBe(0xfeff)
  expect(lines).toHaveLength(1 + 4 + 4 + 4 + categories.length)
  expect(lines[0]).toBe('competencia;secao;indicador;valor_brl')
  expect(lines).toContain('"2026-01";"resumo";"Receitas";200,00')
  expect(lines).toContain('"2025-12";"resumo";"Receitas";300,00')
  expect(lines).toContain('"2026-01";"resumo";"Saldo livre";-65,00')
  expect(lines).toContain('"2026-01";"diferenca_absoluta";"Receitas";-100,00')
  expect(lines).toContain('"2026-01";"diferenca_absoluta";"Despesas";0,00')
  expect(lines).toContain('"2026-01";"diferenca_absoluta";"Saldo livre";-100,00')
  expect(lines.slice(-3)).toEqual([
    '"2026-01";"categoria";"Moradia";100,00',
    '"2026-01";"categoria";"Alimentacao";40,00',
    '"2026-01";"categoria";"Lazer";5,00',
  ])
  expect(categories.map(({ categoria }) => categoria)).toEqual(['LAZER', 'MORADIA', 'ALIMENTACAO'])
  expect(csv).not.toContain('Bearer ')
  expect(csv).not.toContain('token')
})

it('permite categorias validamente vazias sem inventar linha ou total', () => {
  expect(canExportMonthlyReport(selected, previous, [])).toBe(true)
  const csv = buildMonthlyReportCsv(selected, previous, [])
  expect(csv.slice(1).trimEnd().split('\r\n')).toHaveLength(13)
  expect(csv).not.toContain('"categoria"')
})

it.each([
  ['fórmula', '=HYPERLINK("https://invalid.test")'],
  ['prefixo após tabulação', '\t@SUM(1,1)\r\n=2'],
  ['sinal de soma', '+cmd'],
  ['sinal de subtração', '-1+2'],
])('neutraliza %s em célula de texto sem criar novas linhas', (_case, injected) => {
  const category = { categoria: injected as GastoCategoria['categoria'], valor: 1 }
  const csv = buildMonthlyReportCsv(selected, previous, [category])
  const lines = csv.slice(1).trimEnd().split('\r\n')
  expect(lines).toHaveLength(14)
  expect(lines[13]).toMatch(/^"2026-01";"categoria";"'/)
  expect(lines[13]).toContain(';1,00')
  expect(lines[13]).not.toMatch(/[\r\n\t]/)
  if (injected.includes('"')) expect(lines[13]).toContain('""')
})

it.each([
  ['fração de centavo', 100.001],
  ['valor além da precisão', Number.MAX_SAFE_INTEGER],
])('recusa exportar %s sem trocar o valor por zero', (_case, invalid) => {
  const unsafe = { ...selected, receitas: invalid }
  expect(canExportMonthlyReport(unsafe, previous, [])).toBe(false)
  expect(() => buildMonthlyReportCsv(unsafe, previous, [])).toThrow('precisão disponível')
  expect(differenceInCents(invalid, previous.receitas)).toBeNull()
})

it('recusa categoria com fração de centavo mesmo se os dois resumos forem válidos', () => {
  const category: GastoCategoria = { categoria: 'MORADIA', valor: 0.001 }
  expect(canExportMonthlyReport(selected, previous, [category])).toBe(false)
  expect(() => buildMonthlyReportCsv(selected, previous, [category])).toThrow()
})
