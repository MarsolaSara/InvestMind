import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { authApi } from '../api/auth'
import {
  clearConfirmationEmail,
  readConfirmationEmail,
  storeConfirmationEmail,
} from '../auth/flow-state'
import { readNotice } from '../auth/navigation-state'
import { AuthLayout } from '../components/AuthLayout'
import { FormFeedback } from '../components/FormFeedback'
import { feedbackFromError } from '../components/feedback'
import type { Feedback } from '../components/feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function ConfirmEmailPage() {
  const location = useLocation()
  const [email, setEmail] = useState(readConfirmationEmail)
  const [code, setCode] = useState('')
  const [confirmed, setConfirmed] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [resending, setResending] = useState(false)
  const [feedback, setFeedback] = useState<Feedback | null>(() => {
    const notice = readNotice(location.state)
    return notice ? { kind: 'info', message: notice } : null
  })
  useDocumentTitle('Confirmar e-mail')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmitting(true)
    setFeedback(null)

    try {
      await authApi.confirmEmail({
        email: email.trim().toLowerCase(),
        codigo: code,
      })
      clearConfirmationEmail()
      setConfirmed(true)
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setSubmitting(false)
    }
  }

  async function handleResend() {
    const normalizedEmail = email.trim().toLowerCase()
    if (!normalizedEmail) {
      setFeedback({
        kind: 'error',
        message: 'Informe o e-mail antes de solicitar um novo código.',
      })
      return
    }

    setResending(true)
    setFeedback(null)

    try {
      await authApi.resendEmailCode(normalizedEmail)
      storeConfirmationEmail(normalizedEmail)
      setFeedback({
        kind: 'success',
        message: 'Um novo código de confirmação foi enviado.',
      })
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setResending(false)
    }
  }

  return (
    <AuthLayout
      eyebrow="Confirmação de cadastro"
      title={confirmed ? 'E-mail confirmado' : 'Confirme seu e-mail'}
      description={
        confirmed
          ? 'Seu acesso está pronto para iniciar o login em duas etapas.'
          : 'Informe o código de 6 números enviado após o cadastro.'
      }
      footer={
        !confirmed && <p><Link to="/entrar">Voltar para o login</Link></p>
      }
    >
      {confirmed ? (
        <div className="success-state" role="status">
          <span aria-hidden="true">✓</span>
          <h2>Cadastro verificado</h2>
          <p>Agora você pode entrar com sua senha e confirmar o 2FA.</p>
          <Link className="form-submit" to="/entrar">
            Ir para o login
          </Link>
        </div>
      ) : (
        <>
          <FormFeedback feedback={feedback} />

          <form className="auth-form" onSubmit={handleSubmit}>
            <label className="form-field">
              <span>E-mail cadastrado</span>
              <input
                type="email"
                name="email"
                autoComplete="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="voce@exemplo.com"
                required
                autoFocus={!email}
              />
            </label>

            <label className="form-field">
              <span>Código de confirmação</span>
              <input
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
                autoFocus={Boolean(email)}
              />
            </label>

            <button className="form-submit" type="submit" disabled={submitting}>
              {submitting ? 'Confirmando e-mail…' : 'Confirmar e-mail'}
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
        </>
      )}
    </AuthLayout>
  )
}
