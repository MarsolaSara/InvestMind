import { expect, it } from 'vitest'
import { estimateInvestmentCents, formatInvestmentCents, formatInvestmentUnitPrice, projectInvestmentBalanceCents } from './investmentAmount'

// Apenas valores sintéticos: replica a escala e o arredondamento do backend sem escrever dados reais.
it.each([
  { quantity: '1', price: '1.005', cents: 101 },
  { quantity: '2', price: '0.5025', cents: 101 },
  { quantity: '2', price: '0.5024', cents: 100 },
  { quantity: '0.00000001', price: '500000', cents: 1 },
  { quantity: '0002.0', price: '0.5025', cents: 101 },
])('arredonda $quantity × $price em centavos como HALF_UP', ({ quantity, price, cents }) => {
  expect(estimateInvestmentCents(quantity, price)).toBe(cents)
})

it.each([
  { quantity: '', price: '1' },
  { quantity: '1', price: '' },
  { quantity: '1', price: '0' },
  { quantity: '0.00000001', price: '0.0001' },
  { quantity: '1e2', price: '1' },
  { quantity: '1', price: '1.00001' },
  { quantity: '1.000000001', price: '1' },
  { quantity: '100000000000', price: '1' },
  { quantity: '12345678901.12345678', price: '1' },
  { quantity: '99999999999', price: '999999999999999.9999' },
])('não apresenta prévia irrepresentável para $quantity × $price', ({ quantity, price }) => {
  expect(estimateInvestmentCents(quantity, price)).toBeNull()
})

it('formata os centavos inteiros sem arredondar uma segunda vez por Number', () => {
  expect(formatInvestmentCents(101)).toBe('R$\u00a01,01')
  expect(formatInvestmentCents(-1)).toBe('-R$\u00a00,01')
  expect(formatInvestmentCents(Number.MAX_SAFE_INTEGER)).toBe('R$\u00a090.071.992.547.409,91')
})

it('preserva até quatro casas no preço unitário, sem transformá-lo no total arredondado', () => {
  expect(formatInvestmentUnitPrice('1.005')).toBe('R$\u00a01,005')
  expect(formatInvestmentUnitPrice('0.0001')).toBe('R$\u00a00,0001')
  expect(formatInvestmentUnitPrice('2')).toBe('R$\u00a02,00')
})

it('projeta saldo apenas quando saldo e resultado cabem em centavos seguros', () => {
  expect(projectInvestmentBalanceCents(1, 101, 'COMPRA')).toBe(-1)
  expect(projectInvestmentBalanceCents(1, 101, 'VENDA')).toBe(201)
  expect(projectInvestmentBalanceCents(1.001, 101, 'VENDA')).toBeNull()
  expect(projectInvestmentBalanceCents(Number.MAX_SAFE_INTEGER, 101, 'VENDA')).toBeNull()
})
