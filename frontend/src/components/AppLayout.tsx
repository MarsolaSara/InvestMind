import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { financeApi } from '../api/finance'
import { authApi } from '../api/auth'
import { ApiError } from '../api/http'
import { storeAuthNotice } from '../auth/flow-state'
import { useAuth } from '../auth/useAuth'
import { initials } from '../utils/format'
import { Icon, type IconName } from './Icon'
import { ThemeToggle } from './ThemeToggle'

const navigation: Array<{ to: string; label: string; icon: IconName; end?: boolean }> = [
  { to: '/app', label: 'Visão geral', icon: 'dashboard', end: true },
  { to: '/app/transacoes', label: 'Movimentações', icon: 'transactions' },
  { to: '/app/contas', label: 'Contas', icon: 'wallet' },
  { to: '/app/cartoes', label: 'Cartões', icon: 'card' },
  { to: '/app/orcamentos', label: 'Orçamentos', icon: 'budget' },
  { to: '/app/relatorios', label: 'Relatórios', icon: 'chart' },
  { to: '/app/investimentos', label: 'Investimentos', icon: 'investments' },
  { to: '/app/metas', label: 'Metas', icon: 'target' },
  { to: '/app/assistente', label: 'InvestMind AI', icon: 'sparkles' },
]

const pageTitles: Record<string, string> = {
  '/app': 'Visão geral',
  '/app/transacoes': 'Movimentações',
  '/app/contas': 'Contas',
  '/app/cartoes': 'Cartões',
  '/app/orcamentos': 'Orçamentos',
  '/app/relatorios': 'Relatórios',
  '/app/investimentos': 'Investimentos',
  '/app/metas': 'Metas',
  '/app/assistente': 'InvestMind AI',
  '/app/notificacoes': 'Notificações',
  '/app/perfil': 'Meu perfil',
}

export function AppLayout() {
  const { session, signOut } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [menuOpen, setMenuOpen] = useState(false)
  const [notificationCount, setNotificationCount] = useState<number | null>(null)
  const [countRevision, setCountRevision] = useState(0)
  const [signingOut, setSigningOut] = useState(false)
  const menuButtonRef = useRef<HTMLButtonElement>(null)
  const sidebarRef = useRef<HTMLElement>(null)
  const sidebarCloseRef = useRef<HTMLButtonElement>(null)
  const email = session?.claims.sub ?? ''
  const refreshNotificationCount = useCallback(() => setCountRevision((current) => current + 1), [])

  useEffect(() => {
    if (!session) return
    let active = true
    financeApi.notificacoesNaoLidas(session.token)
      .then((count) => {
        if (active) setNotificationCount(Number.isSafeInteger(count) && count >= 0 ? count : null)
      })
      .catch(() => { if (active) setNotificationCount(null) })
    return () => { active = false }
  }, [countRevision, location.pathname, session])

  useEffect(() => {
    if (!menuOpen) return
    document.body.classList.add('navigation-open')
    sidebarCloseRef.current?.focus()

    const handleMenuKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMenuOpen(false)
        menuButtonRef.current?.focus()
        return
      }
      if (event.key !== 'Tab') return

      const focusable = Array.from(sidebarRef.current?.querySelectorAll<HTMLElement>(
        'a[href], button:not([disabled]), [tabindex]:not([tabindex="-1"])',
      ) ?? [])
      const first = focusable[0]
      const last = focusable[focusable.length - 1]
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault()
        last?.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault()
        first?.focus()
      }
    }
    document.addEventListener('keydown', handleMenuKeyDown)
    return () => {
      document.removeEventListener('keydown', handleMenuKeyDown)
      document.body.classList.remove('navigation-open')
    }
  }, [menuOpen])

  const currentTitle = location.pathname.startsWith('/app/investimentos/')
    ? 'Detalhes do ativo'
    : pageTitles[location.pathname] ?? 'InvestMind'
  const greeting = useMemo(() => {
    const hour = new Date().getHours()
    if (hour < 12) return 'Bom dia'
    if (hour < 18) return 'Boa tarde'
    return 'Boa noite'
  }, [])

  async function handleSignOut() {
    if (!session || signingOut) return
    setSigningOut(true)
    let notice = 'Sessão encerrada no servidor.'
    try {
      await authApi.logout(session.token)
    } catch (error) {
      notice = error instanceof ApiError && error.status === 401
        ? 'Sessão já expirada. Acesso removido desta aba.'
        : 'Acesso removido desta aba. Não foi possível confirmar a revogação no servidor; altere sua senha se suspeitar de acesso indevido.'
    }
    storeAuthNotice(notice)
    signOut()
    navigate('/entrar', { replace: true })
  }

  return (
    <div className="dashboard-shell">
      <a className="skip-link" href="#workspace-content">Pular para o conteúdo</a>
      {menuOpen && <button type="button" className="sidebar-overlay" aria-label="Fechar menu" onClick={() => { setMenuOpen(false); menuButtonRef.current?.focus() }} />}
      <aside ref={sidebarRef} id="app-sidebar" className={`sidebar${menuOpen ? ' sidebar--open' : ''}`} aria-label="Menu da aplicação" role={menuOpen ? 'dialog' : undefined} aria-modal={menuOpen || undefined}>
        <button ref={sidebarCloseRef} className="sidebar-close" type="button" aria-label="Fechar menu" onClick={() => { setMenuOpen(false); menuButtonRef.current?.focus() }}>
          <Icon name="close" />
        </button>
        <NavLink className="app-brand" to="/app" aria-label="InvestMind — visão geral" onClick={() => setMenuOpen(false)}>
          <span className="app-brand-mark"><span /></span>
          <span><strong>InvestMind</strong><small>Seu dinheiro, mais claro</small></span>
        </NavLink>

        <nav className="sidebar-nav" aria-label="Navegação principal">
          <p>Organizar</p>
          {navigation.slice(0, 4).map((item) => (
            <NavLink key={item.to} to={item.to} end={item.end} onClick={() => setMenuOpen(false)} className={({ isActive }) => isActive ? 'active' : undefined}>
              <Icon name={item.icon} size={19} /><span>{item.label}</span>
            </NavLink>
          ))}
          <p>Planejar e crescer</p>
          {navigation.slice(4).map((item) => (
            <NavLink key={item.to} to={item.to} onClick={() => setMenuOpen(false)} className={({ isActive }) => isActive ? 'active' : undefined}>
              <Icon name={item.icon} size={19} /><span>{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar-insight">
          <span><Icon name="sparkles" size={17} /></span>
          <strong>Uma decisão por vez</strong>
          <p>Mantenha seus lançamentos em dia para enxergar o mês com clareza.</p>
        </div>

        <div className="sidebar-user">
          <span className="avatar">{initials(email)}</span>
          <div><strong>{email.split('@')[0] || 'Minha conta'}</strong><small>{email}</small></div>
          <button type="button" onClick={handleSignOut} disabled={signingOut} aria-label="Sair" title="Sair"><Icon name="logout" size={18} /></button>
        </div>
      </aside>

      <div className="app-workspace">
        <header className="workspace-topbar">
          <div className="workspace-title">
            <button ref={menuButtonRef} className="mobile-menu" type="button" onClick={() => setMenuOpen(true)} aria-label="Abrir menu" aria-expanded={menuOpen} aria-controls="app-sidebar"><Icon name="menu" /></button>
            <div><span>{greeting}</span><strong>{currentTitle}</strong></div>
          </div>
          <div className="topbar-tools">
            <ThemeToggle compact />
            <NavLink className="notification-button" to="/app/notificacoes" aria-label={notificationCount === null ? 'Notificações — contagem não confirmada' : `${notificationCount} notificações não lidas`}>
              <Icon name="bell" size={19} />
              {notificationCount !== null && notificationCount > 0 && <span>{notificationCount > 9 ? '9+' : notificationCount}</span>}
            </NavLink>
            <NavLink className="topbar-profile" to="/app/perfil">
              <span className="avatar avatar--small">{initials(email)}</span>
              <span>Minha conta</span>
              <Icon name="chevron-right" size={15} />
            </NavLink>
          </div>
        </header>
        <main className="workspace-content" id="workspace-content"><Outlet context={{ refreshNotificationCount }} /></main>
      </div>
    </div>
  )
}
