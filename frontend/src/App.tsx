import { useState } from 'react'
import './App.css'

type ApiStatus = 'idle' | 'loading' | 'online' | 'offline'

interface HealthResponse {
  status?: string
}

const apiUrl = (import.meta.env.VITE_API_URL ?? 'http://localhost:8080')
  .replace(/\/$/, '')

const statusContent: Record<
  ApiStatus,
  { label: string; description: string }
> = {
  idle: {
    label: 'Não verificada',
    description: 'Valide a conexão local quando o backend estiver em execução.',
  },
  loading: {
    label: 'Verificando',
    description: 'Consultando a readiness probe da API InvestMind.',
  },
  online: {
    label: 'API disponível',
    description: 'Backend V1 conectado e pronto para receber requisições.',
  },
  offline: {
    label: 'API indisponível',
    description: 'Confirme se o Docker Compose está ativo na porta 8080.',
  },
}

function ShieldIcon() {
  return (
    <svg aria-hidden="true" viewBox="0 0 24 24">
      <path d="M12 2.8 20 6v5.6c0 4.9-3.3 8.1-8 9.6-4.7-1.5-8-4.7-8-9.6V6l8-3.2Z" />
      <path d="m8.8 12 2.1 2.1 4.6-4.7" />
    </svg>
  )
}

function ChartIcon() {
  return (
    <svg aria-hidden="true" viewBox="0 0 24 24">
      <path d="M4 19V5" />
      <path d="M4 19h16" />
      <path d="m7 15 3.2-3.4 3 2.1L19 7.5" />
    </svg>
  )
}

function WalletIcon() {
  return (
    <svg aria-hidden="true" viewBox="0 0 24 24">
      <path d="M4 7.5h14.5A1.5 1.5 0 0 1 20 9v9a2 2 0 0 1-2 2H5a3 3 0 0 1-3-3V6a3 3 0 0 1 3-3h12v4.5" />
      <path d="M15 12h5v4h-5a2 2 0 0 1 0-4Z" />
    </svg>
  )
}

function App() {
  const [apiStatus, setApiStatus] = useState<ApiStatus>('idle')

  async function checkApi() {
    setApiStatus('loading')
    const controller = new AbortController()
    const timeoutId = window.setTimeout(() => controller.abort(), 5000)

    try {
      const response = await fetch(`${apiUrl}/actuator/health/readiness`, {
        headers: { Accept: 'application/json' },
        signal: controller.signal,
      })
      const health = (await response.json()) as HealthResponse

      setApiStatus(response.ok && health.status === 'UP' ? 'online' : 'offline')
    } catch {
      setApiStatus('offline')
    } finally {
      window.clearTimeout(timeoutId)
    }
  }

  const currentStatus = statusContent[apiStatus]

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="#inicio">
          <span className="brand-mark">
            IM
          </span>
          <span>InvestMind</span>
        </a>

        <span className="release-badge">
          <span aria-hidden="true" /> Backend V1 congelado
        </span>
      </header>

      <main id="inicio">
        <section className="hero" aria-labelledby="hero-title">
          <div className="hero-copy">
            <p className="eyebrow">Clareza para decidir melhor</p>
            <h1 id="hero-title">
              Sua vida financeira,
              <span> em uma visão completa.</span>
            </h1>
            <p className="hero-description">
              Contas, cartões, investimentos e metas conectados em uma
              experiência segura, simples e construída para decisões reais.
            </p>

            <div className="hero-actions">
              <button
                className="primary-action"
                type="button"
                onClick={checkApi}
                disabled={apiStatus === 'loading'}
              >
                {apiStatus === 'loading' ? 'Verificando…' : 'Verificar conexão'}
              </button>
              <a
                className="secondary-action"
                href={`${apiUrl}/swagger-ui.html`}
                target="_blank"
                rel="noreferrer"
              >
                Explorar API <span aria-hidden="true">↗</span>
              </a>
            </div>
          </div>

          <aside className="status-card" aria-live="polite">
            <div className="status-card-header">
              <div>
                <p>Ambiente local</p>
                <h2>Integração da API</h2>
              </div>
              <span className={`status-dot status-dot--${apiStatus}`} />
            </div>

            <div className="status-display">
              <span>Status atual</span>
              <strong>{currentStatus.label}</strong>
              <p>{currentStatus.description}</p>
            </div>

            <div className="endpoint">
              <span>Endpoint</span>
              <code>{apiUrl}</code>
            </div>
          </aside>
        </section>

        <section className="foundation" aria-labelledby="foundation-title">
          <div className="section-heading">
            <p className="eyebrow">Fundação pronta</p>
            <h2 id="foundation-title">Backend sólido. Frontend em construção.</h2>
          </div>

          <div className="feature-grid">
            <article className="feature-card">
              <span className="feature-icon"><ShieldIcon /></span>
              <h3>Segurança desde o login</h3>
              <p>2FA obrigatório, tokens revogáveis e isolamento de dados.</p>
            </article>

            <article className="feature-card">
              <span className="feature-icon"><WalletIcon /></span>
              <h3>Finanças integradas</h3>
              <p>Ledger, cartões e investimentos refletidos no patrimônio.</p>
            </article>

            <article className="feature-card">
              <span className="feature-icon"><ChartIcon /></span>
              <h3>Decisões com contexto</h3>
              <p>Metas, orçamentos e evolução em uma visão consolidada.</p>
            </article>
          </div>
        </section>
      </main>

      <footer>
        <span>InvestMind</span>
        <span>Frontend React · marco inicial</span>
      </footer>
    </div>
  )
}

export default App
