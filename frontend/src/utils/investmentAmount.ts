const quantityScale = 100_000_000n
const priceScale = 10_000n
const centsDivisor = (quantityScale * priceScale) / 100n
const maxSafeCents = BigInt(Number.MAX_SAFE_INTEGER)
const integerFormatter = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 0 })

function scaledDecimal(raw: string, integerDigits: number, fractionDigits: number): bigint | null {
  const match = /^(\d+)(?:\.(\d+))?$/.exec(raw.trim())
  if (!match) return null
  const integer = match[1].replace(/^0+(?=\d)/, '')
  const fraction = match[2] ?? ''
  if (integer.length > integerDigits || fraction.length > fractionDigits) return null
  return BigInt(integer) * 10n ** BigInt(fractionDigits)
    + BigInt(fraction.padEnd(fractionDigits, '0') || '0')
}

function decimalSentAsNumber(raw: string): string | null {
  const value = Number(raw)
  if (!Number.isFinite(value) || value <= 0) return null
  const match = /^(\d+)(?:\.(\d+))?(?:e([+-]?\d+))?$/.exec(String(value))
  if (!match) return null
  const digits = match[1] + (match[2] ?? '')
  const point = match[1].length + Number(match[3] ?? 0)
  if (point < -19 || point > 19) return null
  if (point <= 0) return `0.${'0'.repeat(-point)}${digits}`
  if (point >= digits.length) return `${digits}${'0'.repeat(point - digits.length)}`
  return `${digits.slice(0, point)}.${digits.slice(point)}`
}

export function estimateInvestmentCents(quantity: string, price: string): number | null {
  const units = scaledDecimal(quantity, 11, 8)
  const unitPrice = scaledDecimal(price, 15, 4)
  if (units === null || unitPrice === null || units <= 0n || unitPrice <= 0n) return null

  // O cliente envia Number no JSON. Uma conversão que alteraria o decimal digitado
  // não pode produzir uma prévia que difira do valor efetivamente enviado.
  if (scaledDecimal(decimalSentAsNumber(quantity) ?? '', 11, 8) !== units
    || scaledDecimal(decimalSentAsNumber(price) ?? '', 15, 4) !== unitPrice) return null

  // BigDecimal.multiply(...).setScale(2, HALF_UP) do backend, para fatores positivos.
  const cents = (units * unitPrice + centsDivisor / 2n) / centsDivisor
  return cents > 0n && cents <= maxSafeCents ? Number(cents) : null
}

export function projectInvestmentBalanceCents(
  balance: number,
  totalCents: number,
  mode: 'COMPRA' | 'VENDA',
): number | null {
  const balanceCents = Math.round(balance * 100)
  if (!Number.isSafeInteger(balanceCents) || balance !== balanceCents / 100) return null
  const projected = balanceCents + (mode === 'COMPRA' ? -totalCents : totalCents)
  return Number.isSafeInteger(projected) ? projected : null
}

export function formatInvestmentCents(cents: number): string {
  if (!Number.isSafeInteger(cents)) throw new Error('Valor monetário não representável em centavos seguros.')
  const absolute = BigInt(Math.abs(cents))
  const integer = Number(absolute / 100n)
  const fraction = String(absolute % 100n).padStart(2, '0')
  return `${cents < 0 ? '-' : ''}R$\u00a0${integerFormatter.format(integer)},${fraction}`
}

export function formatInvestmentUnitPrice(price: string): string {
  const scaled = scaledDecimal(price, 15, 4)
  if (scaled === null || scaled <= 0n) throw new Error('Preço unitário não representável.')
  const integer = Number(scaled / priceScale)
  const fraction = String(scaled % priceScale).padStart(4, '0').replace(/0+$/, '').padEnd(2, '0')
  return `R$\u00a0${integerFormatter.format(integer)},${fraction}`
}
