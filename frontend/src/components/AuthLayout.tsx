import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { Brand } from './Brand'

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
      <header className="auth-topbar">
        <Brand />
        <Link className="back-link" to="/">
          <span aria-hidden="true">←</span> Voltar ao início
        </Link>
      </header>

      <main className="auth-main">
        <aside className="auth-intro" aria-labelledby="auth-intro-title">
          <p className="eyebrow">Acesso protegido</p>
          <p className="auth-intro-title" id="auth-intro-title">
            Duas etapas. Uma visão financeira segura.
          </p>
          <p className="auth-intro-description">
            Sua senha inicia o acesso e um código temporário confirma que é
            realmente você.
          </p>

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
