import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { Brand } from './Brand'
import { Icon } from './Icon'
import { ThemeToggle } from './ThemeToggle'

interface AuthLayoutProps {
  eyebrow: string
  title: string
  description: string
  children: ReactNode
  footer?: ReactNode
}

export function AuthLayout({
  eyebrow,
  title,
  description,
  children,
  footer,
}: AuthLayoutProps) {
  return (
    <div className="auth-shell">
      <a className="skip-link" href="#auth-content">Pular para o conteúdo</a>
      <div className="auth-ambient" aria-hidden="true">
        <span />
        <span />
      </div>
      <header className="auth-topbar">
        <Brand />
        <div className="auth-topbar-actions">
          <ThemeToggle compact />
          <Link className="back-link" to="/">
            <span aria-hidden="true">←</span> Voltar ao início
          </Link>
        </div>
      </header>

      <main className="auth-main" id="auth-content">
        <aside className="auth-intro" aria-labelledby="auth-intro-title">
          <div className="auth-intro-copy">
            <p className="eyebrow"><span /> Acesso protegido</p>
            <p className="auth-intro-title" id="auth-intro-title">
              Sua vida financeira começa em um acesso seguro.
            </p>
            <p className="auth-intro-description">
              Uma experiência privada, clara e protegida em duas etapas — antes
              mesmo de mostrar qualquer número.
            </p>
          </div>

          <div className="auth-preview" aria-hidden="true">
            <header>
              <span className="auth-preview-brand"><Icon name="shield" size={16} /></span>
              <div><small>InvestMind Guard</small><strong>Sessão protegida</strong></div>
              <span className="auth-preview-status"><i /> ativo</span>
            </header>
            <div className="auth-preview-balance">
              <span>Visão consolidada</span>
              <strong>R$ ••••••</strong>
              <small>Seus valores só aparecem depois do 2FA</small>
            </div>
            <div className="auth-preview-chart">
              <i /><i /><i /><i /><i /><i /><i />
            </div>
            <footer>
              <span><Icon name="check" size={13} /> E-mail confirmado</span>
              <span><Icon name="check" size={13} /> Código temporário</span>
            </footer>
          </div>

          <ul className="security-list">
            <li>
              <span aria-hidden="true">01</span>
              Código de segurança com validade limitada
            </li>
            <li>
              <span aria-hidden="true">02</span>
              Sessão encerrada automaticamente ao expirar
            </li>
            <li>
              <span aria-hidden="true">03</span>
              Histórico preservado com isolamento por usuário
            </li>
          </ul>
        </aside>

        <section className="auth-card" aria-labelledby="auth-page-title">
          <div className="auth-card-heading">
            <p className="eyebrow">{eyebrow}</p>
            <h1 id="auth-page-title">{title}</h1>
            <p>{description}</p>
          </div>

          {children}

          {footer && <div className="auth-card-footer">{footer}</div>}
        </section>
      </main>
    </div>
  )
}
