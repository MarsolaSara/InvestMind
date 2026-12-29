import { useId, useMemo } from 'react'
import type { MercadoHistoricoPonto } from '../../api/finance'
import { currency, date } from '../../utils/format'
import { EmptyState } from '../ui'

export function PriceChart({ points, ticker, source = 'mercado' }: {
  points: MercadoHistoricoPonto[]
  ticker: string
  source?: 'mercado' | 'operacoes' | 'cotacao'
}) {
  const gradientId = useId().replace(/:/g, '')
  const series = useMemo(() => points
    .map((point) => ({ ...point, value: point.fechamentoAjustado ?? point.fechamento }))
    .filter((point): point is typeof point & { value: number } => (
      typeof point.value === 'number' && Number.isFinite(point.value)
    )), [points])

  if (series.length === 0) {
    return <EmptyState icon="chart" title="Histórico indisponível" description="A fonte não retornou preços válidos para este período." />
  }

  const width = 900
  const height = 300
  const paddingX = 18
  const paddingY = 20
  const values = series.map((point) => point.value)
  const min = Math.min(...values)
  const max = Math.max(...values)
  const spread = max - min || Math.max(max * 0.02, 1)
  const singlePoint = series.length === 1
  const coordinates = series.map((point, index) => {
    const x = singlePoint
      ? width / 2
      : paddingX + (index / (series.length - 1)) * (width - paddingX * 2)
    const y = singlePoint
      ? height / 2
      : paddingY + ((max - point.value) / spread) * (height - paddingY * 2)
    return { x, y }
  })
  const line = coordinates.map(({ x, y }, index) => `${index === 0 ? 'M' : 'L'} ${x.toFixed(2)} ${y.toFixed(2)}`).join(' ')
  const lastCoordinate = coordinates[coordinates.length - 1]
  const lastPoint = series[series.length - 1]
  const area = `${line} L ${lastCoordinate?.x ?? width} ${height} L ${coordinates[0].x} ${height} Z`

  return (
    <div className="price-chart">
      <div className="price-chart-range">
        {singlePoint ? (
          <span>Preço disponível <strong>{currency(max)}</strong></span>
        ) : (
          <><span>{source === 'operacoes' ? 'Maior preço registrado' : 'Máxima'} <strong>{currency(max)}</strong></span><span>{source === 'operacoes' ? 'Menor preço registrado' : 'Mínima'} <strong>{currency(min)}</strong></span></>
        )}
      </div>
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-labelledby={`${gradientId}-title`} preserveAspectRatio="none">
        <title id={`${gradientId}-title`}>{source === 'operacoes'
          ? `Preços informados nas operações de ${ticker}; não são cotações históricas`
          : source === 'cotacao'
            ? `Cotação disponível de ${ticker}; sem série histórica`
            : `Histórico de fechamento de ${ticker}`}</title>
        <defs>
          <linearGradient id={gradientId} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="currentColor" stopOpacity="0.28" />
            <stop offset="100%" stopColor="currentColor" stopOpacity="0" />
          </linearGradient>
        </defs>
        {!singlePoint && <path className="price-chart-area" d={area} fill={`url(#${gradientId})`} />}
        {!singlePoint && <path className="price-chart-line" d={line} />}
        {singlePoint && <circle className="price-chart-point" cx={coordinates[0].x} cy={coordinates[0].y} r="8" />}
      </svg>
      <div className={`price-chart-dates${singlePoint ? ' single' : ''}`}><span>{source === 'cotacao' && !series[0].data ? 'Data da cotação não informada' : date(series[0].data)}</span>{!singlePoint && <span>{date(lastPoint?.data)}</span>}</div>
    </div>
  )
}
