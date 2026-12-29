import { useEffect } from 'react'
import { Link } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { ThemeToggle } from '../components/ThemeToggle'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

const features = [
  {
    icon: 'wallet' as const,
    title: 'Tudo que você movimenta',
    description:
      'Contas, receitas, despesas e transferências organizadas em um histórico confiável.',
    tone: 'green',
  },
  {
    icon: 'card' as const,
    title: 'Cartões sem surpresa',
    description:
      'Compras parceladas, limite disponível, faturas e pagamentos na competência correta.',
    tone: 'purple',
  },
  {
    icon: 'budget' as const,
    title: 'Planejamento que avisa',
    description:
      'Orçamentos por categoria mostram quando o mês pede uma mudança de rota.',
    tone: 'orange',
  },
  {
    icon: 'investments' as const,
    title: 'Patrimônio conectado',
    description:
      'Carteira, rentabilidade e saldos reunidos para mostrar sua evolução de verdade.',
    tone: 'blue',
  },
]

export function HomePage() {
  useDocumentTitle('InvestMind — Sua vida financeira mais clara')

  useEffect(() => {
    const elements = Array.from(document.querySelectorAll<HTMLElement>('[data-reveal]'))

    if (!('IntersectionObserver' in window)) {
      elements.forEach((element) => element.classList.add('is-visible'))
      return undefined
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return
          entry.target.classList.add('is-visible')
          observer.unobserve(entry.target)
        })
      },
      { threshold: 0.14, rootMargin: '0px 0px -48px' },
    )

    elements.forEach((element) => observer.observe(element))
    return () => observer.disconnect()
  }, [])

  return (
    <div className="landing-shell">
      <a className="skip-link" href="#landing-content">Pular para o conteúdo</a>
      <div className="landing-ambient" aria-hidden="true">
        <span className="landing-ambient-orb landing-ambient-orb--one" />
        <span className="landing-ambient-orb landing-ambient-orb--two" />
        <span className="landing-ambient-grid" />
      </div>
      <header className="landing-nav">
        <Link className="landing-brand" to="/" aria-label="InvestMind — início">
          <span className="landing-brand-mark"><span /></span>
          <span>InvestMind</span>
        </Link>

        <nav aria-label="Navegação da apresentação">
          <a href="#recursos">Recursos</a>
          <a href="#como-funciona">Como funciona</a>
          <a href="#seguranca">Segurança</a>
        </nav>

        <div className="landing-nav-actions">
          <ThemeToggle compact />
          <Link className="landing-login" to="/entrar">Entrar</Link>
          <Link className="landing-button landing-button--small" to="/cadastro">
            Começar agora
          </Link>
        </div>
      </header>

      <main id="landing-content">
        <section className="landing-hero" aria-labelledby="landing-title">
          <div className="landing-hero-copy">
            <span className="landing-pill">
              <span className="landing-pill-pulse" />
              Seu cockpit financeiro pessoal
            </span>
            <h1 id="landing-title">
              Seu dinheiro faz mais sentido quando você <em>enxerga o todo.</em>
            </h1>
            <p>
              Organize contas, cartões, investimentos e metas em uma experiência
              simples, segura e criada para a sua vida real.
            </p>
            <div className="landing-hero-actions">
              <Link className="landing-button" to="/cadastro">
                Criar minha conta <Icon name="arrow-right" size={17} />
              </Link>
              <a className="landing-watch" href="#recursos">
                <span><Icon name="eye" size={17} /></span>
                Conhecer a plataforma
              </a>
            </div>
            <div className="landing-trust-row">
              <span><Icon name="shield" size={15} /> Login com 2FA</span>
              <span><Icon name="check" size={15} /> Sem conexão bancária</span>
              <span><Icon name="check" size={15} /> Seus dados isolados</span>
            </div>
            <div className="landing-mini-metrics" aria-label="Resumo dos recursos">
              <div><strong>360°</strong><span>da vida financeira</span></div>
              <div><strong>2FA</strong><span>em todo acesso</span></div>
              <div><strong>1 lugar</strong><span>para decidir melhor</span></div>
            </div>
          </div>

          <div className="landing-product" role="img" aria-label="Prévia visual do painel sem dados financeiros ou informações de usuários">
            <span className="landing-glow landing-glow--one" />
            <span className="landing-glow landing-glow--two" />
            <div className="product-window">
              <aside className="product-sidebar">
                <span className="product-logo"><span /></span>
                <div className="product-menu">
                  <i className="active"><Icon name="dashboard" size={14} /></i>
                  <i><Icon name="transactions" size={14} /></i>
                  <i><Icon name="wallet" size={14} /></i>
                  <i><Icon name="card" size={14} /></i>
                  <i><Icon name="investments" size={14} /></i>
                </div>
                <span className="product-avatar"><Icon name="user" size={12} /></span>
              </aside>
              <div className="product-main">
                <header>
                  <div><small>Visão geral</small><strong>Seu painel</strong></div>
                  <div className="product-live"><span>Prévia sem dados</span></div>
                  <span><Icon name="bell" size={14} /></span>
                </header>
                <div className="product-title"><div><small>Seu patrimônio</small><strong>Uma visão completa.</strong></div></div>
                <div className="product-top-grid">
                  <article className="product-balance">
                    <small>Patrimônio total</small>
                    <strong>—</strong>
                    <span>Nenhum dado financeiro nesta prévia</span>
                    <footer><div><small>Investido</small><b>—</b></div><div><small>Saldo em contas</small><b>—</b></div></footer>
                  </article>
                  <article className="product-flow">
                    <div><small>Fluxo mensal</small><b>Entradas e saídas</b></div>
                    <p className="product-empty-copy">Os valores surgem quando você registra suas movimentações.</p>
                    <footer><small>Receitas</small><b>—</b><small>Despesas</small><b>—</b></footer>
                  </article>
                </div>
                <div className="product-bottom-grid">
                  <article className="product-activity">
                    <div><small>Movimentações</small><b>Atividade recente</b></div>
                    <p className="product-empty-copy">Seus registros aparecem aqui após o primeiro lançamento.</p>
                  </article>
                  <article className="product-goal">
                    <div><small>Meta em foco</small><b>Seus planos</b></div>
                    <strong>—</strong>
                    <small>Crie uma meta para acompanhar seu progresso.</small>
                    <div className="product-orbit"><Icon name="target" size={18} /></div>
                  </article>
                </div>
              </div>
            </div>
            <div className="floating-card floating-card--goal">
              <span><Icon name="target" size={16} /></span>
              <div><small>Planejamento</small><strong>Crie e acompanhe suas metas</strong></div>
            </div>
            <div className="floating-card floating-card--safe">
              <span><Icon name="shield" size={16} /></span>
              <div><small>Acesso protegido</small><strong>2FA por e-mail</strong></div>
            </div>
          </div>
        </section>

        <section className="landing-proof" aria-label="Diferenciais da plataforma" data-reveal>
          <div><strong>Uma visão</strong><span>para toda a vida financeira</span></div>
          <div><strong>Dados reais</strong><span>sem planilhas paralelas</span></div>
          <div><strong>Decisões claras</strong><span>com contexto e progresso</span></div>
          <div><strong>Segurança</strong><span>desde o primeiro acesso</span></div>
        </section>

        <section className="landing-features" id="recursos" aria-labelledby="features-title">
          <header className="landing-section-heading" data-reveal>
            <span>Organize hoje. Evolua sempre.</span>
            <h2 id="features-title">Tudo em seu lugar, sem perder a simplicidade.</h2>
            <p>O InvestMind conecta cada parte da sua rotina financeira para você entender o presente e planejar o próximo passo.</p>
          </header>
          <div className="landing-feature-grid">
            {features.map((feature) => (
              <article className={`landing-feature landing-feature--${feature.tone}`} key={feature.title} data-reveal>
                <span><Icon name={feature.icon} size={22} /></span>
                <h3>{feature.title}</h3>
                <p>{feature.description}</p>
                <i><Icon name="arrow-right" size={16} /></i>
              </article>
            ))}
          </div>
        </section>

        <section className="landing-journey" id="como-funciona">
          <div className="journey-visual" data-reveal>
            <span className="journey-shape" />
            <article className="journey-card journey-card--main">
              <header><span><Icon name="chart" /></span><div><small>Evolução mensal</small><strong>Seu caminho fica visível</strong></div></header>
              <div className="journey-chart journey-chart--empty">
                <Icon name="chart" size={22} />
                <p>A evolução é calculada a partir dos seus registros.</p>
              </div>
              <footer><span>Sem gráfico fictício nesta prévia</span></footer>
            </article>
            <article className="journey-card journey-card--mini"><span><Icon name="sparkles" /></span><div><small>Próximo passo</small><strong>Defina uma meta financeira</strong></div></article>
          </div>
          <div className="journey-copy" data-reveal>
            <span className="landing-section-label">Como funciona</span>
            <h2>Da organização à evolução, em três passos.</h2>
            <div className="journey-steps">
              <article><span>01</span><div><h3>Registre sua realidade</h3><p>Adicione contas, saldos e movimentações no seu ritmo, sem integração bancária obrigatória.</p></div></article>
              <article><span>02</span><div><h3>Enxergue os padrões</h3><p>Dashboard, categorias e orçamentos transformam lançamentos em uma visão útil do mês.</p></div></article>
              <article><span>03</span><div><h3>Avance com intenção</h3><p>Metas e investimentos mostram onde você está e o que falta para chegar ao próximo objetivo.</p></div></article>
            </div>
          </div>
        </section>

        <section className="landing-security" id="seguranca">
          <div className="security-copy" data-reveal>
            <span className="landing-section-label">Segurança por padrão</span>
            <h2>Seus planos são pessoais. Seus dados também.</h2>
            <p>A proteção não é um detalhe da experiência: ela começa no cadastro e acompanha cada sessão.</p>
            <div className="security-points">
              <span><Icon name="check" size={15} /> Confirmação de e-mail e 2FA obrigatório</span>
              <span><Icon name="check" size={15} /> Sessão limitada à aba e tokens com expiração</span>
              <span><Icon name="check" size={15} /> Isolamento dos dados de cada usuário</span>
            </div>
          </div>
          <div className="security-seal" data-reveal>
            <span className="security-rings" />
            <div><Icon name="shield" size={42} /><strong>Acesso protegido</strong><small>Segurança em duas etapas</small></div>
          </div>
        </section>

        <section className="landing-cta" data-reveal>
          <span className="cta-orb cta-orb--one" />
          <span className="cta-orb cta-orb--two" />
          <div>
            <span>Comece com o que você tem hoje</span>
            <h2>Clareza financeira muda o jeito de decidir.</h2>
            <p>Crie sua conta, organize os primeiros números e veja o todo ganhar forma.</p>
          </div>
          <Link className="landing-button landing-button--light" to="/cadastro">
            Criar minha conta <Icon name="arrow-right" size={17} />
          </Link>
        </section>
      </main>

      <footer className="landing-footer">
        <Link className="landing-brand" to="/">
          <span className="landing-brand-mark"><span /></span>
          <span>InvestMind</span>
        </Link>
        <p>Organização financeira e investimentos em uma visão clara.</p>
        <nav><Link to="/entrar">Entrar</Link><Link to="/cadastro">Criar conta</Link></nav>
        <span>© {new Date().getFullYear()} InvestMind</span>
      </footer>
    </div>
  )
}
