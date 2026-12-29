import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  financeApi,
  type MercadoAtivoResumo,
  type TipoAtivo,
} from '../../api/finance'
import { useAuth } from '../../auth/useAuth'
import { Icon } from '../Icon'
import { currency, label, percent } from '../../utils/format'
import { readableError } from '../../hooks/useApiResource'

type MarketFilter = 'TODOS' | Extract<TipoAtivo, 'ACAO' | 'FII' | 'ETF' | 'BDR'>

const filters: Array<{ value: MarketFilter; text: string }> = [
  { value: 'TODOS', text: 'Todos' },
  { value: 'ACAO', text: 'Ações' },
  { value: 'FII', text: 'FIIs' },
  { value: 'ETF', text: 'ETFs' },
  { value: 'BDR', text: 'BDRs' },
]

function updatedAt(value: string | null) {
  if (!value) return 'Horário não informado pela fonte'
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return 'Horário não informado pela fonte'
  return `Atualizado em ${new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short',
    timeStyle: 'short',
  }).format(parsed)}`
}

export function MarketExplorer() {
  const { session } = useAuth()
  const navigate = useNavigate()
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState<MarketFilter>('TODOS')
  const [assets, setAssets] = useState<MercadoAtivoResumo[]>([])
  const [lastUpdate, setLastUpdate] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [focused, setFocused] = useState(false)

  useEffect(() => {
    if (!session) return
    let active = true
    const controller = new AbortController()
    const timer = window.setTimeout(() => {
      setLoading(true)
      setError(null)
      financeApi.buscarMercado(
        session.token,
        query.trim(),
        filter === 'TODOS' ? null : filter,
        controller.signal,
      )
        .then((response) => {
          if (!active) return
          setAssets(response.resultados)
          setLastUpdate(response.atualizadoEm)
        })
        .catch((reason: unknown) => {
          if (active) setError(readableError(reason))
        })
        .finally(() => {
          if (active) setLoading(false)
        })
    }, query.trim() ? 350 : 0)

    return () => {
      active = false
      window.clearTimeout(timer)
      controller.abort()
    }
  }, [filter, query, session])

  const openAsset = (ticker: string) => {
    setFocused(false)
    navigate(`/app/investimentos/${encodeURIComponent(ticker)}`)
  }

  return (
    <section className="market-panel" aria-labelledby="market-title">
      <div className="market-heading">
        <div>
          <span className="panel-kicker">Mercado B3</span>
          <h2 id="market-title">Encontre um ativo pelo nome ou ticker</h2>
          <p>Cotações informativas fornecidas pela brapi. Não há envio de ordens à bolsa.</p>
        </div>
        <span className="market-updated"><i />{updatedAt(lastUpdate)}</span>
      </div>

      <div className="market-toolbar">
        <div className="market-search">
          <Icon name="chart" size={18} />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value.slice(0, 60))}
            onFocus={() => setFocused(true)}
            onBlur={() => window.setTimeout(() => setFocused(false), 120)}
            placeholder="Busque por nome ou ticker"
            aria-label="Buscar ativos por nome ou ticker"
            aria-controls="market-autocomplete"
            autoComplete="off"
          />
          {loading && <span className="market-spinner" aria-label="Buscando ativos" />}
          {focused && query.trim() && assets.length > 0 && (
            <div id="market-autocomplete" className="market-autocomplete" role="listbox">
              {assets.slice(0, 6).map((asset) => (
                <button
                  type="button"
                  role="option"
                  aria-selected="false"
                  key={asset.ticker}
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => openAsset(asset.ticker)}
                >
                  <span>{asset.ticker.slice(0, 2)}</span>
                  <div><strong>{asset.ticker}</strong><small>{asset.nome ?? label(asset.tipoAtivo)}</small></div>
                  <b>{asset.preco == null ? '—' : currency(asset.preco)}</b>
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="market-filters" role="group" aria-label="Filtrar ativos por tipo">
          {filters.map((option) => (
            <button
              type="button"
              key={option.value}
              className={filter === option.value ? 'active' : undefined}
              aria-pressed={filter === option.value}
              onClick={() => setFilter(option.value)}
            >
              {option.text}
            </button>
          ))}
        </div>
      </div>

      {error && (
        <div className="market-inline-error" role="alert">
          <Icon name="warning" size={18} />
          <div><strong>Mercado temporariamente indisponível</strong><span>{error}</span></div>
        </div>
      )}

      {!error && !loading && assets.length === 0 && (
        <div className="market-empty">
          <Icon name="chart" />
          <strong>Nenhum ativo encontrado</strong>
          <span>Tente outro nome, ticker ou filtro.</span>
        </div>
      )}

      {!error && assets.length > 0 && (
        <div className="market-grid" aria-live="polite">
          {assets.map((asset) => {
            const positive = (asset.variacaoPercentual ?? 0) >= 0
            return (
              <button type="button" className="market-card" key={asset.ticker} onClick={() => openAsset(asset.ticker)}>
                <span className="market-symbol">{asset.ticker.slice(0, 2)}</span>
                <span className="market-card-arrow"><Icon name="arrow-right" size={16} /></span>
                <div className="market-card-name">
                  <strong>{asset.ticker}</strong>
                  <small>{asset.nome ?? label(asset.tipoAtivo)}</small>
                </div>
                <div className="market-card-price">
                  <strong>{asset.preco == null ? 'Cotação indisponível' : currency(asset.preco)}</strong>
                  {asset.variacaoPercentual != null && (
                    <span className={positive ? 'positive' : 'negative'}>
                      <Icon name={positive ? 'arrow-up' : 'arrow-down'} size={13} />
                      {percent(Math.abs(asset.variacaoPercentual))}
                    </span>
                  )}
                </div>
                <span className="market-type">{label(asset.tipoAtivo)}</span>
              </button>
            )
          })}
        </div>
      )}
    </section>
  )
}
