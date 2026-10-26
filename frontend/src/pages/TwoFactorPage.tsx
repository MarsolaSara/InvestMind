import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import {
  clearPendingTwoFactor,
  readPendingTwoFactor,
} from '../auth/flow-state'
import { useAuth } from '../auth/useAuth'
import { AuthLayout } from '../components/AuthLayout'
import { FormFeedback } from '../components/FormFeedback'
import { feedbackFromError } from '../components/feedback'
import type { Feedback } from '../components/feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { readNotice } from '../auth/navigation-state'

export function TwoFactorPage() {
  const location = useLocation()
  const navigate = useNavigate()
  const { authenticate } = useAuth()
  const [pending] = useState(readPendingTwoFactor)
  const [code, setCode] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [resending, setResending] = useState(false)
  const [feedback, setFeedback] = useState<Feedback | null>(() => {
    const notice = readNotice(location.state)
    return notice ? { kind: 'info', message: notice } : null
  })
  useDocumentTitle('Verificação em duas etapas')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!pending) {
      return
    }

    setSubmitting(true)
    setFeedback(null)

    try {
      const response = await authApi.verifyTwoFactor({
        desafioId: pending.challengeId,
        codigo: code,
      })
      authenticate(response.token)
      clearPendingTwoFactor()
      navigate(pending.destination, { replace: true })
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setSubmitting(false)
    }
  }

  async function handleResend() {
    if (!pending) {
      return
    }

    setResending(true)
    setFeedback(null)

    try {
      await authApi.resendTwoFactor(pending.challengeId)
      setFeedback({
        kind: 'success',
        message: 'Um novo código foi enviado para o seu e-mail.',
      })
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setResending(false)
    }
  }

  if (!pending) {
    return (
      <AuthLayout
        eyebrow="Verificação interrompida"
        title="Inicie o acesso novamente"
        description="O desafio de segurança não está mais disponível nesta aba."
        footer={<p><Link to="/entrar">Voltar para o login</Link></p>}
      >
        <div className="empty-auth-state">
          <span aria-hidden="true">↻</span>
          <p>Digite seu e-mail e senha para solicitar um novo código.</p>
          <Link className="form-submit" to="/entrar">
            Reiniciar acesso
          </Link>
        </div>
      </AuthLayout>
    )
  }

  return (
    <AuthLayout
      eyebrow="Etapa 2 de 2"
      title="Confirme que é você"
      description="Digite o código de 6 números enviado para o seu e-mail. Ele expira em 10 minutos."
      footer={
        <p>
          Precisa recomeçar?{' '}
          <Link to="/entrar" onClick={clearPendingTwoFactor}>
            Voltar para o login
          </Link>
        </p>
      }
    >
      <FormFeedback feedback={feedback} />

      <form className="auth-form" onSubmit={handleSubmit}>
        <div className="form-field">
          <label htmlFor="two-factor-code">Código de segurança</label>
          <input
            id="two-factor-code"
            className="code-input"
            type="text"
            name="codigo"
            autoComplete="one-time-code"
            inputMode="numeric"
            pattern="[0-9]{6}"
            maxLength={6}
            value={code}
            onChange={(event) =>
              setCode(event.target.value.replace(/\D/g, '').slice(0, 6))
            }
            placeholder="000000"
            required
            autoFocus
            aria-describedby="two-factor-code-hint"
          />
          <small id="two-factor-code-hint">
            Use somente os seis números recebidos.
          </small>
        </div>

        <button className="form-submit" type="submit" disabled={submitting}>
          {submitting ? 'Confirmando código…' : 'Confirmar e entrar'}
        </button>

        <button
          className="form-secondary-button"
          type="button"
          onClick={handleResend}
          disabled={resending}
        >
          {resending ? 'Enviando novo código…' : 'Reenviar código'}
        </button>
      </form>
    </AuthLayout>
  )
}
