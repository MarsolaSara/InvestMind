import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import {
  clearRecoveryEmail,
  readRecoveryEmail,
} from '../auth/flow-state'
import { readNotice } from '../auth/navigation-state'
import { AuthLayout } from '../components/AuthLayout'
import { FormFeedback } from '../components/FormFeedback'
import { feedbackFromError } from '../components/feedback'
import type { Feedback } from '../components/feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function ResetPasswordPage() {
  const location = useLocation()
  const navigate = useNavigate()
  const [email, setEmail] = useState(readRecoveryEmail)
  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [passwordConfirmation, setPasswordConfirmation] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [feedback, setFeedback] = useState<Feedback | null>(() => {
    const notice = readNotice(location.state)
    return notice ? { kind: 'info', message: notice } : null
  })
  useDocumentTitle('Redefinir senha')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setFeedback(null)

    if (password !== passwordConfirmation) {
      setFeedback({
        kind: 'error',
        title: 'Senhas diferentes',
        message: 'A confirmação deve ser igual à nova senha.',
      })
      return
    }

    setSubmitting(true)

    try {
      await authApi.resetPassword({
        email: email.trim().toLowerCase(),
        codigo: code,
        novaSenha: password,
        confirmacaoSenha: passwordConfirmation,
      })
      clearRecoveryEmail()
      navigate('/entrar', {
        replace: true,
        state: {
          notice: 'Senha redefinida. Entre novamente para receber seu 2FA.',
        },
      })
    } catch (error) {
      setFeedback(feedbackFromError(error))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout
      eyebrow="Código recebido"
      title="Defina uma nova senha"
      description="Use o código de 6 números e escolha uma senha diferente da atual."
      footer={
        <p>
          Não recebeu o código? <Link to="/recuperar-senha">Solicitar novamente</Link>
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
            required
            autoFocus={!email}
          />
        </label>

        <label className="form-field">
          <span>Código de recuperação</span>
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

        <div className="form-grid">
          <label className="form-field">
            <span>Nova senha</span>
            <input
              type="password"
              name="novaSenha"
              autoComplete="new-password"
              minLength={8}
              maxLength={64}
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
          </label>

          <label className="form-field">
            <span>Confirmar nova senha</span>
            <input
              type="password"
              name="confirmacaoSenha"
              autoComplete="new-password"
              minLength={8}
              maxLength={64}
              value={passwordConfirmation}
              onChange={(event) => setPasswordConfirmation(event.target.value)}
              required
            />
          </label>
        </div>

        <p className="form-hint">Use entre 8 e 64 caracteres.</p>

        <button className="form-submit" type="submit" disabled={submitting}>
          {submitting ? 'Redefinindo senha…' : 'Salvar nova senha'}
        </button>
      </form>
    </AuthLayout>
  )
}
