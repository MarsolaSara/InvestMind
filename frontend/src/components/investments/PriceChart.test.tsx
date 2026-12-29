import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { PriceChart } from './PriceChart'

describe('PriceChart', () => {
  it('renderiza um único preço válido sem gerar coordenadas inválidas', () => {
    const { container } = render(<PriceChart ticker="VALE3" points={[{
      data: '2026-11-08',
      abertura: null,
      maxima: null,
      minima: null,
      fechamento: 62,
      fechamentoAjustado: null,
      volume: null,
    }]} />)

    expect(screen.getByText(/Preço disponível/)).toBeInTheDocument()
    const point = container.querySelector('.price-chart-point')
    expect(point).toBeInTheDocument()
    expect(point?.getAttribute('cx')).not.toContain('NaN')
    expect(point?.getAttribute('cy')).not.toContain('NaN')
  })

  it('não apresenta preços das operações como máximas e mínimas de mercado', () => {
    render(<PriceChart ticker="TESTE3" source="operacoes" points={[
      { data: '2026-11-01', abertura: null, maxima: null, minima: null, fechamento: 20, fechamentoAjustado: null, volume: null },
      { data: '2026-11-02', abertura: null, maxima: null, minima: null, fechamento: 30, fechamentoAjustado: null, volume: null },
    ]} />)
    expect(screen.getByRole('img', { name: /Preços informados nas operações de TESTE3; não são cotações históricas/ })).toBeInTheDocument()
    expect(screen.getByText('Maior preço registrado')).toBeInTheDocument()
    expect(screen.getByText('Menor preço registrado')).toBeInTheDocument()
    expect(screen.queryByText('Máxima')).not.toBeInTheDocument()
    expect(screen.queryByText('Mínima')).not.toBeInTheDocument()
  })

  it('não inventa a data de uma cotação sem horário confirmado', () => {
    render(<PriceChart ticker="PETR4" source="cotacao" points={[{
      data: '', abertura: null, maxima: null, minima: null,
      fechamento: 38, fechamentoAjustado: null, volume: null,
    }]} />)
    expect(screen.getByText('Data da cotação não informada')).toBeInTheDocument()
    expect(screen.getByRole('img', { name: /Cotação disponível de PETR4/ }).querySelectorAll('circle')).toHaveLength(1)
  })
})
