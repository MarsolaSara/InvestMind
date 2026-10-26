import { useNavigate } from 'react-router-dom'
import { Brand } from '../components/Brand'
import { storeAuthNotice } from '../auth/flow-state'
import { useAuth } from '../auth/useAuth'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function DashboardPage() {
  const { session, signOut } = useAuth()
  const navigate = useNavigate()
  useDocumentTitle('Visão geral')

  function handleSignOut() {
    storeAuthNotice('Sessão encerrada com segurança.')
    signOut()
    navigate('/entrar', { replace: true })
  }

  return (
    <div className="private-shell">
      <header className="private-topbar">
        <Brand />
        <div className="private-user">
          <span>{session?.claims.sub}</span>
          <button type="button" onClick={handleSignOut}>Sair</button>
        </div>
      </header>

      <main className="private-main">
        <section className="welcome-card" aria-labelledby="welcome-title">
          <p className="eyebrow">Autenticação concluída</p>
          <h1 id="welcome-title">Seu acesso seguro está pronto.</h1>
          <p>
            Login, verificação em duas etapas e sessão protegida já estão
            conectados ao backend V1. Os módulos financeiros entram no próximo
            fluxo do frontend.
          </p>

          <dl className="session-details">
            <div>
              <dt>Conta</dt>
              <dd>{session?.claims.sub}</dd>
            </div>
            <div>
              <dt>Perfil</dt>
              <dd>{session?.claims.role === 'ADMIN' ? 'Administrador' : 'Usuário'}</dd>
            </div>
            <div>
              <dt>Identificador</dt>
              <dd>#{session?.claims.id}</dd>
            </div>
          </dl>
        </section>
      </main>
    </div>
  )
}
