import { Link } from 'react-router-dom'
import { Brand } from '../components/Brand'
import { ThemeToggle } from '../components/ThemeToggle'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function NotFoundPage() {
  useDocumentTitle('Página não encontrada')

  return (
    <div className="not-found-shell">
      <header className="not-found-topbar"><Brand /><ThemeToggle compact /></header>
      <main>
        <p className="eyebrow">Erro 404</p>
        <h1>Esta página não existe.</h1>
        <p>O endereço pode ter mudado ou ter sido digitado incorretamente.</p>
        <Link className="primary-action" to="/">Voltar ao início</Link>
      </main>
    </div>
  )
}
