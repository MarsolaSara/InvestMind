import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import {
  consumeAuthNotice,
  storePendingTwoFactor,
} from '../auth/flow-state'
import { readDestination, readNotice } from '../auth/navigation-state'
import { AuthLayout } from '../components/AuthLayout'
import { FormFeedback } from '../components/FormFeedback'
import { feedbackFromError } from '../components/feedback'
import type { Feedback } from '../components/feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function LoginPage() {
  const location = useLocation()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [feedback, setFeedback] = useState<Feedback | null>(() => {
    const notice = readNotice(location.state) ?? consumeAuthNotice()
    return notice ? { kind: 'success', message: notice } : null
  })
  useDocumentTitle('Entrar')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmitting(true)
    setFeedback(null)

    try {
      const response = await authApi.login({
        email: email.trim().toLowerCase(),
        senha: password,
      })

      if (!response.twoFactorRequired || !response.desafioId) {
        throw new Error('A API não iniciou a verificação em duas etapas.')
      }

      storePendingTwoFactor({
        challengeId: response.desafioId,
        destination: readDestination(location.state),
      })
      navigate('/verificar-2fa', {
        state: { notice: response.mensagem },
      })
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      eyebrow="Etapa 1 de 2"
      title="Entre na sua conta"
      description="Informe suas credenciais para receber o código de segurança."
      footer={
        <p>
          Ainda não tem uma conta? <Link to="/cadastro">Criar cadastro</Link>
        </p>
      }
    >
      <FormFeedback feedback={feedback} />

      <form className="auth-form" onSubmit={handleSubmit}>
        <label className="form-field">
          <span>E-mail</span>
          <input
            type="email"
            name="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="voce@exemplo.com"
            required
            autoFocus
          />
        </label>

        <div className="form-field">
          <div className="field-label-row">
            <label htmlFor="login-password">Senha</label>
            <Link to="/recuperar-senha">Esqueci minha senha</Link>
          </div>
          <input
            id="login-password"
            type="password"
            name="senha"
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />
        </div>

        <button className="form-submit" type="submit" disabled={submitting}>
          {submitting ? 'Validando credenciais…' : 'Continuar com segurança'}
        </button>
      </form>
    </AuthLayout>
  )
}
